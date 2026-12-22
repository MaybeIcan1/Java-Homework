package cn.edu.course.im.server;

import cn.edu.course.im.common.Protocol;

import java.io.IOException;

/**
 * 服务端启动入口。
 */
public final class ChatServerApp {

    private ChatServerApp() {
    }

    public static void main(String[] args) {
        int port = Protocol.DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ex) {
                System.err.println("端口参数不是数字: " + args[0]);
                System.exit(1);
            }
        }

        ChatServer server = new ChatServer(port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "server-shutdown"));

        try {
            System.out.println("Starting server on port " + port + " ...");
            server.start();
        } catch (IOException ex) {
            System.err.println("服务端启动失败，端口 " + port + " 可能被占用："
                    + ex.getMessage());
        }
    }
}