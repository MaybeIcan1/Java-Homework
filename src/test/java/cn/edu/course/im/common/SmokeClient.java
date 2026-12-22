package cn.edu.course.im.common;

import cn.edu.course.im.common.ChatMessage;
import cn.edu.course.im.common.MessageCodec;
import cn.edu.course.im.common.MessageType;
import cn.edu.course.im.common.Protocol;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * 没有 GUI 时用来验证服务端的最小控制台客户端。
 *
 * 用法：
 *   java ... cn.edu.course.im.tools.SmokeClient 127.0.0.1 8888 小明
 * 输入普通文字 = 群聊；/to 小红 晚上好 = 私聊；/quit = 退出。
 */
public final class SmokeClient {

    private SmokeClient() {
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : Protocol.DEFAULT_HOST;
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Protocol.DEFAULT_PORT;
        String name = args.length > 2 ? args[2]
                : "smoke-" + (System.currentTimeMillis() % 10000);

        try (Socket socket = new Socket(host, port)) {
            socket.setSoTimeout(Protocol.LOGIN_TIMEOUT_MS);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());

            MessageCodec.writeFrame(out, ChatMessage.login(name));
            ChatMessage response = MessageCodec.readFrame(in);
            System.out.println("LOGIN: " + describe(response));
            if (response.getType() != MessageType.LOGIN_OK) {
                return;
            }

            socket.setSoTimeout(0);
            Thread reader = new Thread(() -> {
                try {
                    while (true) {
                        ChatMessage message = MessageCodec.readFrame(in);
                        System.out.println("<< " + describe(message));
                    }
                } catch (IOException ex) {
                    System.out.println("<< disconnected: " + ex.getMessage());
                }
            }, "smoke-reader");
            reader.setDaemon(true);
            reader.start();

            BufferedReader console = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line;
            while ((line = console.readLine()) != null) {
                String text = line.trim();
                if (text.isEmpty()) {
                    continue;
                }
                if ("/quit".equalsIgnoreCase(text)) {
                    MessageCodec.writeFrame(out, ChatMessage.logout(name));
                    break;
                }
                if (text.startsWith("/to ")) {
                    String rest = text.substring(4).trim();
                    int space = rest.indexOf(' ');
                    if (space <= 0 || space == rest.length() - 1) {
                        System.out.println("用法：/to 昵称 消息");
                        continue;
                    }
                    String target = rest.substring(0, space);
                    String body = rest.substring(space + 1);
                    MessageCodec.writeFrame(out, ChatMessage.text(name, target, body));
                } else {
                    MessageCodec.writeFrame(out, ChatMessage.text(name, text));
                }
            }
        }
    }

    private static String describe(ChatMessage message) {
        String image = message.hasImage()
                ? " [image " + message.getImageData().length + " bytes]" : "";
        return message.getType() + " " + message.getSender()
                + " -> " + message.getTarget() + ": " + message.getText() + image;
    }
}