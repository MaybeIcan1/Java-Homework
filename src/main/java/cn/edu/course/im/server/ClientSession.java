package cn.edu.course.im.server;

import cn.edu.course.im.common.ChatMessage;
import cn.edu.course.im.common.MessageCodec;
import cn.edu.course.im.common.ProtocolException;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;

/***
 *  每个客户端连接的服务端视图
 *
 *  每个session有自己的读循环，运行在服务端线程池中。
 */

public class ClientSession {
    private final ChatServer server;

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Object writeLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile String username;
    public ClientSession(ChatServer server, Socket socket) throws IOException {
        this.server = server;
        this.socket = socket;
        this.socket.setTcpNoDelay(true);
        this.in = new DataInputStream(socket.getInputStream());
        this.out = new DataOutputStream(socket.getOutputStream());
    }

    public void readLoop() {
        try {
            while (!isClosed()) {
                ChatMessage message;
                try {
                    message = MessageCodec.readFrame(in);
                } catch (EOFException ex) {
                    break; // 正常关闭
                }
                server.getRouter().route(this, message);
                if (isClosed()) {
                    break;
                }
            }
        } catch (ProtocolException ex) {
            ServerLog.warn("PROTOCOL", "remote=" + remoteAddress() + " reason=" + ex.getMessage());
            send(ChatMessage.error("协议错误，连接关闭"));
        } catch (IOException ex) {
            if (!isClosed()) {
                ServerLog.info("DISCONNECT", "user=" + username + " remote=" + remoteAddress()
                        + " reason=" + ex.getMessage());
            }
        } catch (RuntimeException ex) {
            ServerLog.error("SESSION", "user=" + username + " remote=" + remoteAddress(), ex);
        } finally {
            close();
            server.onSessionClosed(this);
        }
    }
    /*
        发送按一帧进行，失败关闭连接
     */
    public void send(ChatMessage message){
        if(isClosed()){
            return;
        }
        synchronized (writeLock){
            if(isClosed()){
                return;
            }
            try{
                MessageCodec.writeFrame(out,message);
            }catch (IOException ex){
                ServerLog.warn("SEND","user="+username+" remote=" + remoteAddress()
                +" reason="+ex.getMessage());
                close();
            }
        }
    }
    public void close(){
        if(!closed.compareAndSet(false,true)){
            return;
        }
        try {
            socket.close();
        }catch (IOException ignored){

        }
    }

    public boolean isClosed(){
        return closed.get();
    }
    public String remoteAddress(){
        return String.valueOf(socket.getRemoteSocketAddress());
    }
    public boolean isLoggedIn() {
        return username != null;
    }
    public String getUsername() {
        return username;
    }
    void setUsername(String username) {
        this.username = username;
    }

    public ChatServer getServer() {
        return server;
    }
}
