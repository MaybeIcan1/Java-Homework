package cn.edu.course.im.client;

import cn.edu.course.im.common.ChatMessage;
import cn.edu.course.im.common.MessageCodec;
import cn.edu.course.im.common.MessageType;
import cn.edu.course.im.common.Protocol;
import cn.edu.course.im.common.Validation;

import javax.swing.SwingUtilities;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 客户端网络层。
 *
 * <p>登录握手是同步的：在后台线程中建立连接、发送 LOGIN、读取一条响应；
 * 登录成功后才启动接收线程，避免登录页和聊天页的生命周期互相干扰。</p>
 */
public final class ChatClient {

    private final String host;
    private final int port;
    private final Object writeLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private Socket socket;
    private DataInputStream in;
    private DataOutputStream out;
    private volatile String username;
    private volatile ClientEventListener listener;

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    /**
     * 建立连接并完成登录。成功返回 LOGIN_OK 消息；失败抛异常并关闭本地 Socket。
     * 此方法会阻塞，必须放在后台线程（LoginFrame 使用 SwingWorker）。
     */
    public ChatMessage connectAndLogin(String name) throws IOException {
        String validated = Validation.validateUsername(name);
        Socket local = new Socket();
        try {
            local.connect(new InetSocketAddress(host, port), Protocol.CONNECT_TIMEOUT_MS);
            local.setSoTimeout(Protocol.LOGIN_TIMEOUT_MS);
            local.setTcpNoDelay(true);

            DataInputStream input = new DataInputStream(local.getInputStream());
            DataOutputStream output = new DataOutputStream(local.getOutputStream());
            MessageCodec.writeFrame(output, ChatMessage.login(validated));

            ChatMessage response = MessageCodec.readFrame(input);
            if (response.getType() == MessageType.LOGIN_OK) {
                local.setSoTimeout(0);
                this.socket = local;
                this.in = input;
                this.out = output;
                this.username = validated;
                return response;
            }

            closeQuietly(local);
            if (response.getType() == MessageType.LOGIN_FAIL) {
                throw new IOException(response.getText());
            }
            throw new IOException("登录响应异常：" + response.getType());
        } catch (SocketTimeoutException ex) {
            closeQuietly(local);
            throw new IOException("登录超时，请检查服务端是否已启动", ex);
        } catch (IOException ex) {
            closeQuietly(local);
            throw ex;
        }
    }

    /**
     * 启动接收线程。成功后所有回调都在 EDT 中执行。
     */
    public void startReceiver(ClientEventListener listener) {
        if (this.listener != null) {
            throw new IllegalStateException("接收线程已经启动");
        }
        if (in == null) {
            throw new IllegalStateException("还没有登录成功");
        }
        this.listener = listener;
        Thread thread = new Thread(this::receiveLoop, "client-receiver");
        thread.setDaemon(true);
        thread.start();
    }

    private void receiveLoop() {
        try {
            while (!closed.get()) {
                ChatMessage message = MessageCodec.readFrame(in);
                ClientEventListener current = listener;
                if (current != null) {
                    SwingUtilities.invokeLater(() -> current.onMessage(message));
                }
            }
        } catch (EOFException ex) {
            notifyDisconnected("服务器关闭了连接");
        } catch (IOException ex) {
            if (!closed.get()) {
                notifyDisconnected("连接断开：" + ex.getMessage());
            }
        } finally {
            close();
        }
    }

    private void notifyDisconnected(String reason) {
        ClientEventListener current = listener;
        if (current != null && !closed.get()) {
            SwingUtilities.invokeLater(() -> current.onDisconnected(reason));
        }
    }

    public void sendText(String target, String text) throws IOException {
        Validation.validateText(text);
        String normalized = Validation.normalizeTarget(target);
        send(ChatMessage.text(username, normalized, text));
    }

    public void sendImage(String target, String caption, byte[] data) throws IOException {
        String normalized = Validation.normalizeTarget(target);
        send(ChatMessage.image(username, normalized, caption, data));
    }

    private void send(ChatMessage message) throws IOException {
        if (closed.get()) {
            throw new IOException("连接已关闭");
        }
        synchronized (writeLock) {
            if (closed.get()) {
                throw new IOException("连接已关闭");
            }
            try {
                MessageCodec.writeFrame(out, message);
            } catch (IOException ex) {
                close();
                throw ex;
            }
        }
    }

    /**
     * 主动发送 LOGOUT 并关闭。发送失败也继续关闭，避免关闭窗口后进程不退出。
     */
    public void logout() {
        if (closed.get()) {
            return;
        }
        try {
            send(ChatMessage.logout(username));
        } catch (IOException ignored) {
            // 连接已经断开时忽略
        } finally {
            close();
        }
    }

    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        closeQuietly(socket);
    }

    public boolean isConnected() {
        return !closed.get();
    }

    public String getUsername() {
        return username;
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
            // 关闭失败没有可恢复动作
        }
    }
}