package cn.edu.course.im.server;

import java.io.Closeable;
import java.io.IOException;
import java.net.*;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 聊天服务端，多线程，accept线程负责接收链接；连接交给线程池中的ClientSession
 * */
public class ChatServer {
    private final int requestedPort;
    private final ExecutorService pool;
    private final UserRegistry registry = new UserRegistry();
    private final MessageRouter router = new MessageRouter(this,registry);
    private final Set<ClientSession> sessions = ConcurrentHashMap.newKeySet();
    private volatile int port;
    private volatile boolean running;
    private ServerSocket serverSocket;

    public ChatServer(int port){
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("端口必须在 0–65535 之间");
        }
        this.requestedPort = port;
        this.port = port;
        AtomicInteger sequence = new AtomicInteger();
        this.pool = Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "session-worker-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    private synchronized void bind() throws IOException {
        if (running) {
            return;
        }
        ServerSocket socket = new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress(requestedPort));
        this.serverSocket = socket;
        this.port = socket.getLocalPort();
        this.running = true;
        ServerLog.info("START", "port=" + port + " local=" + localAddress());
    }
    private void acceptLoop() {
        try {
            while (running) {
                Socket socket;
                try {
                    socket = serverSocket.accept();
                } catch (SocketException ex) {
                    if (running) {
                        ServerLog.error("ACCEPT", "socket closed unexpectedly", ex);
                    }
                    break;
                } catch (IOException ex) {
                    if (running) {
                        ServerLog.error("ACCEPT", "accept failed", ex);
                    }
                    continue;
                }
                try {
                    ClientSession session = new ClientSession(this, socket);
                    sessions.add(session);
                    pool.execute(session::readLoop);
                    ServerLog.info("CONNECT", "remote=" + session.remoteAddress());
                } catch (IOException ex) {
                    closeQuietly(socket);
                    ServerLog.warn("CONNECT", "create session failed: " + ex.getMessage());
                }
            }
        } catch (RuntimeException ex) {
            ServerLog.error("ACCEPT", "unexpected server error", ex);
        }
    }
    /**
     * 绑定端口并在当前线程阻塞运行 accept 循环。
     */
    public void start() throws IOException {
        bind();
        acceptLoop();
    }

    /**
     * 供测试或后台启动使用：绑定端口后，在守护线程中运行 accept 循环。
     */
    public Thread startAsync() throws IOException {
        bind();
        Thread thread = new Thread(this::acceptLoop, "accept-loop");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    public void stop() {
        if (!running && serverSocket == null) {
            return;
        }
        running = false;
        ServerSocket socket = serverSocket;
        serverSocket = null;
        closeQuietly(socket);
        for (ClientSession session : List.copyOf(sessions)) {
            session.close();
        }
        pool.shutdownNow();
        ServerLog.info("STOP", "port=" + port);
    }
    /**
     * 由 ClientSession 的 finally 调用，保证断线/异常都能清理在线表。
     */
    void onSessionClosed(ClientSession session) {
        sessions.remove(session);
        String username = session.getUsername();
        if (username != null && registry.remove(username, session)) {
            ServerLog.info("LOGOUT", "user=" + username + " remote=" + session.remoteAddress());
            router.broadcastUserList();
            router.broadcastSystem(username + " 下线了");
        }
    }
    public MessageRouter getRouter() {
        return router;
    }
    public int getPort() {
        return port;
    }
    public boolean isRunning() {
        return running;
    }
    private static String localAddress() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (IOException ex) {
            return "unknown";
        }
    }
    private static void closeQuietly(Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (IOException ignored) {
            // 关闭失败没有可恢复动作
        }
    }
}
