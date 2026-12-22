package cn.edu.course.im.server;

import cn.edu.course.im.common.ChatMessage;
import cn.edu.course.im.common.MessageType;
import cn.edu.course.im.common.Protocol;
import cn.edu.course.im.common.Validation;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 服务端业务路由：登录、群聊、私聊、图片、退出。
 */
public final class MessageRouter {

    private final ChatServer server;
    private final UserRegistry registry;

    public MessageRouter(ChatServer server, UserRegistry registry) {
        this.server = server;
        this.registry = registry;
    }

    public void route(ClientSession session, ChatMessage message) {
        if (message == null) {
            return;
        }

        if (!session.isLoggedIn() && message.getType() != MessageType.LOGIN) {
            session.send(ChatMessage.error("请先登录"));
            session.close();
            return;
        }

        switch (message.getType()) {
            case LOGIN -> handleLogin(session, message);
            case LOGOUT -> session.close();
            case TEXT, IMAGE -> handleChat(session, message);
            default -> session.send(ChatMessage.error("客户端不支持的消息类型: " + message.getType()));
        }
    }

    private void handleLogin(ClientSession session, ChatMessage message) {
        if (session.isLoggedIn()) {
            session.send(ChatMessage.error("当前连接已经登录"));
            return;
        }

        String username;
        try {
            username = Validation.validateUsername(message.getSender());
        } catch (IllegalArgumentException ex) {
            session.send(ChatMessage.loginFail(ex.getMessage()));
            session.close();
            ServerLog.warn("LOGIN", "rejected remote=" + session.remoteAddress()
                    + " reason=" + ex.getMessage());
            return;
        }

        if (!registry.register(username, session)) {
            session.send(ChatMessage.loginFail("昵称已被使用，请换一个"));
            session.close();
            ServerLog.warn("LOGIN", "duplicate user=" + username + " remote=" + session.remoteAddress());
            return;
        }

        session.setUsername(username);
        session.send(ChatMessage.loginOk("欢迎 " + username));
        broadcastUserList();
        broadcastSystem(username + " 上线了");
        ServerLog.info("LOGIN", "user=" + username + " remote=" + session.remoteAddress());
    }

    private void handleChat(ClientSession session, ChatMessage message) {
        String target;
        try {
            target = Validation.normalizeTarget(message.getTarget());
            if (message.getType() == MessageType.TEXT) {
                Validation.validateText(message.getText());
            }
        } catch (IllegalArgumentException ex) {
            session.send(ChatMessage.error(ex.getMessage()));
            return;
        }

        ChatMessage outgoing;
        String sender = session.getUsername();
        try {
            if (message.getType() == MessageType.TEXT) {
                outgoing = ChatMessage.text(sender, target, message.getText());
            } else {
                outgoing = ChatMessage.image(sender, target, message.getText(), message.getImageData());
            }
        } catch (IllegalArgumentException ex) {
            session.send(ChatMessage.error(ex.getMessage()));
            return;
        }

        if (Protocol.BROADCAST_TARGET.equals(target)) {
            broadcast(outgoing);
            logChat("BROADCAST", outgoing);
            return;
        }

        ClientSession recipient = registry.find(target);
        if (recipient == null || recipient.isClosed()) {
            session.send(ChatMessage.error("用户 " + target + " 不在线"));
            return;
        }

        Set<ClientSession> receivers = new LinkedHashSet<>();
        receivers.add(session);
        receivers.add(recipient);
        for (ClientSession receiver : receivers) {
            receiver.send(outgoing);
        }
        logChat("PRIVATE", outgoing);
    }

    private void logChat(String scope, ChatMessage message) {
        if (message.getType() == MessageType.IMAGE) {
            byte[] data = message.getImageData();
            ServerLog.info("IMAGE", scope + " from=" + message.getSender()
                    + " target=" + message.getTarget()
                    + " bytes=" + (data == null ? 0 : data.length));
        } else {
            ServerLog.info("TEXT", scope + " from=" + message.getSender()
                    + " target=" + message.getTarget()
                    + " chars=" + message.getText().length());
        }
    }

    public void broadcastUserList() {
        ChatMessage list = ChatMessage.userList(registry.onlineUsers());
        for (ClientSession session : registry.sessions()) {
            session.send(list);
        }
    }

    public void broadcastSystem(String text) {
        broadcast(ChatMessage.system(text));
    }

    public void broadcast(ChatMessage message) {
        for (ClientSession session : registry.sessions()) {
            session.send(message);
        }
    }

    public ChatServer getServer() {
        return server;
    }
}