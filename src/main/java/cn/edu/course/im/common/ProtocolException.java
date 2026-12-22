package cn.edu.course.im.common;

import java.io.IOException;

/**
 * 协议层异常。
 *
 * <p>继承 IOException，调用方可以统一按 IO 错误处理，
 * 需要时再单独识别“协议不匹配 / 帧损坏”。</p>
 */
public class ProtocolException extends IOException {

    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}