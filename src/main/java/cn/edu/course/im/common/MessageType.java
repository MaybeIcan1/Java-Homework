package cn.edu.course.im.common;

/**
 * 协议消息类型。
 *
 * <p>code 是网络上传的 1 字节值，枚举名用于代码可读性。
 * 新增类型时只能追加，不能改动已有 code，否则旧客户端会解析错误。</p>
 */
public enum MessageType {

    LOGIN(1),
    LOGIN_OK(2),
    LOGIN_FAIL(3),
    USER_LIST(4),
    TEXT(5),
    IMAGE(6),
    SYSTEM(7),
    LOGOUT(8),
    ERROR(9);

    private final byte code;

    MessageType(int code) {
        this.code = (byte) code;
    }

    public byte code() {
        return code;
    }

    public static MessageType fromCode(byte code) throws ProtocolException {
        for (MessageType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new ProtocolException("unknown message type: " + code);
    }
}