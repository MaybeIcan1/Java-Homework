package cn.edu.course.im.common;

/**
 * 客户端与服务端共享的协议常量。
 *
 * <p>M1 会在这个包中继续增加 {@code MessageType}、{@code ChatMessage} 和
 * {@code MessageCodec}，把“一条消息如何变成字节、又如何还原”封装起来。</p>
 */
public final class Protocol {

    /** 默认服务端端口。若被占用，可在启动参数或界面中临时换端口。 */
    public static final int DEFAULT_PORT = 8888;

    /** 一个完整帧允许的最大字节数，防止恶意/错误长度耗尽内存。 */
    public static final int MAX_FRAME_BYTES = 4 * 1024 * 1024;

    /** 压缩后的图片最大字节数。 */
    public static final int MAX_IMAGE_BYTES = 2 * 1024 * 1024;

    /** 单条文本最大字符数。 */
    public static final int MAX_TEXT_CHARS = 2000;

    /** 帧头魔数，ASCII "JIM1"。 */
    public static final int MAGIC = 0x4A494D31;

    /** 协议版本，字段变化时递增。 */
    public static final byte VERSION = 1;

    /** 广播消息的 target 取值。 */
    public static final String BROADCAST_TARGET = "*";

    /** 系统消息的发送者名称。 */
    public static final String SERVER_NAME = "系统";

    /** 客户端用户列表里“所有人”的显示文本。 */
    public static final String ALL_USERS_LABEL = "所有人";

    /** 默认服务器地址。 */
    public static final String DEFAULT_HOST = "127.0.0.1";

    /** 连接服务端的超时时间（毫秒）。 */
    public static final int CONNECT_TIMEOUT_MS = 5_000;

    /** 登录握手的读取超时时间（毫秒）。 */
    public static final int LOGIN_TIMEOUT_MS = 5_000;

    private Protocol() {
    }
}
