package cn.edu.course.im.common;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 一条不可变的协议消息。
 *
 * <p>消息类型、发送者、目标、正文、时间和可选图片字节都放在同一个对象里。
 * 图片字节在构造和读取时都做防御性拷贝，避免调用方修改内部状态。</p>
 */
public final class ChatMessage {

    private final MessageType type;
    private final String sender;
    private final String target;
    private final String text;
    private final long timestamp;
    private final byte[] imageData;

    private ChatMessage(MessageType type, String sender, String target, String text,
                        long timestamp, byte[] imageData) {
        this.type = Objects.requireNonNull(type, "type");
        if (sender == null || sender.trim().isEmpty()) {
            throw new IllegalArgumentException("sender 不能为空");
        }
        this.sender = sender.trim();
        this.target = (target == null || target.trim().isEmpty())
                ? Protocol.BROADCAST_TARGET : target.trim();
        this.text = text == null ? "" : text;
        if (this.text.codePointCount(0, this.text.length()) > Protocol.MAX_TEXT_CHARS) {
            throw new IllegalArgumentException("text 超过 " + Protocol.MAX_TEXT_CHARS + " 个字符");
        }
        this.timestamp = timestamp > 0 ? timestamp : System.currentTimeMillis();

        if (type == MessageType.IMAGE) {
            if (imageData == null || imageData.length == 0) {
                throw new IllegalArgumentException("图片消息缺少图片数据");
            }
            if (imageData.length > Protocol.MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("图片超过 " + Protocol.MAX_IMAGE_BYTES + " 字节");
            }
            this.imageData = Arrays.copyOf(imageData, imageData.length);
        } else {
            this.imageData = null;
        }
    }

    public static ChatMessage text(String sender, String text) {
        return text(sender, Protocol.BROADCAST_TARGET, text);
    }

    public static ChatMessage text(String sender, String target, String text) {
        return new ChatMessage(MessageType.TEXT, sender, target, text,
                System.currentTimeMillis(), null);
    }

    /**
     * 编解码器专用工厂：保留网络帧里的原始时间戳和字段。
     * 包内可见，避免外部绕过各类型的语义工厂。
     */
    static ChatMessage of(MessageType type, String sender, String target, String text,
                          long timestamp, byte[] imageData) {
        return new ChatMessage(type, sender, target, text, timestamp, imageData);
    }

    public static ChatMessage image(String sender, String target, String caption, byte[] imageData) {
        return new ChatMessage(MessageType.IMAGE, sender, target, caption,
                System.currentTimeMillis(), imageData);
    }

    public static ChatMessage system(String text) {
        return new ChatMessage(MessageType.SYSTEM, Protocol.SERVER_NAME,
                Protocol.BROADCAST_TARGET, text, System.currentTimeMillis(), null);
    }

    public static ChatMessage login(String username) {
        return new ChatMessage(MessageType.LOGIN, username, Protocol.BROADCAST_TARGET,
                "", System.currentTimeMillis(), null);
    }

    public static ChatMessage loginOk(String text) {
        return new ChatMessage(MessageType.LOGIN_OK, Protocol.SERVER_NAME,
                Protocol.BROADCAST_TARGET, text, System.currentTimeMillis(), null);
    }

    public static ChatMessage loginFail(String reason) {
        return new ChatMessage(MessageType.LOGIN_FAIL, Protocol.SERVER_NAME,
                Protocol.BROADCAST_TARGET, reason, System.currentTimeMillis(), null);
    }

    public static ChatMessage userList(List<String> names) {
        String text = names == null ? "" : String.join("\n", names);
        return new ChatMessage(MessageType.USER_LIST, Protocol.SERVER_NAME,
                Protocol.BROADCAST_TARGET, text, System.currentTimeMillis(), null);
    }

    public static ChatMessage logout(String sender) {
        return new ChatMessage(MessageType.LOGOUT, sender, Protocol.BROADCAST_TARGET,
                "", System.currentTimeMillis(), null);
    }

    public static ChatMessage error(String reason) {
        return new ChatMessage(MessageType.ERROR, Protocol.SERVER_NAME,
                Protocol.BROADCAST_TARGET, reason, System.currentTimeMillis(), null);
    }

    public MessageType getType() {
        return type;
    }

    public String getSender() {
        return sender;
    }

    public String getTarget() {
        return target;
    }

    public String getText() {
        return text;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public byte[] getImageData() {
        return imageData == null ? null : Arrays.copyOf(imageData, imageData.length);
    }

    public boolean hasImage() {
        return imageData != null;
    }

    public boolean isPrivate() {
        return !Protocol.BROADCAST_TARGET.equals(target);
    }

    @Override
    public String toString() {
        return type + "{sender='" + sender + "', target='" + target
                + "', chars=" + text.length()
                + ", imageBytes=" + (imageData == null ? 0 : imageData.length) + "}";
    }
}