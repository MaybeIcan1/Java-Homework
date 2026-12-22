package cn.edu.course.im.common;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 自定义二进制帧编解码器。
 *
 * <pre>
 * 帧 = int32 payloadLength + payload
 * payload = int32 magic + byte version + byte type + int64 timestamp
 *         + string sender + string target + string text
 *         + int32 imageLength + bytes image
 * string = int32 length + UTF-8 bytes
 * </pre>
 */
public final class MessageCodec {

    private MessageCodec() {
    }

    public static void writeFrame(DataOutputStream out, ChatMessage message) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream payload = new DataOutputStream(buffer)) {
            payload.writeInt(Protocol.MAGIC);
            payload.writeByte(Protocol.VERSION);
            payload.writeByte(message.getType().code());
            payload.writeLong(message.getTimestamp());
            writeString(payload, message.getSender());
            writeString(payload, message.getTarget());
            writeString(payload, message.getText());

            byte[] image = message.getImageData();
            int imageLength = image == null ? 0 : image.length;
            if (imageLength > Protocol.MAX_IMAGE_BYTES) {
                throw new ProtocolException("image too large: " + imageLength);
            }
            payload.writeInt(imageLength);
            if (image != null) {
                payload.write(image);
            }
        }

        byte[] bytes = buffer.toByteArray();
        if (bytes.length == 0 || bytes.length > Protocol.MAX_FRAME_BYTES) {
            throw new ProtocolException("frame too large: " + bytes.length);
        }
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }

    public static ChatMessage readFrame(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length <= 0 || length > Protocol.MAX_FRAME_BYTES) {
            throw new ProtocolException("bad frame length: " + length);
        }

        byte[] bytes = new byte[length];
        in.readFully(bytes);

        try (DataInputStream payload = new DataInputStream(new ByteArrayInputStream(bytes))) {
            int magic = payload.readInt();
            if (magic != Protocol.MAGIC) {
                throw new ProtocolException("bad magic: 0x" + Integer.toHexString(magic));
            }
            byte version = payload.readByte();
            if (version != Protocol.VERSION) {
                throw new ProtocolException("unsupported version: " + version);
            }
            MessageType type = MessageType.fromCode(payload.readByte());
            long timestamp = payload.readLong();
            String sender = readString(payload);
            String target = readString(payload);
            String text = readString(payload);

            int imageLength = payload.readInt();
            if (imageLength < 0 || imageLength > Protocol.MAX_IMAGE_BYTES) {
                throw new ProtocolException("bad image length: " + imageLength);
            }
            byte[] image = null;
            if (imageLength > 0) {
                image = new byte[imageLength];
                payload.readFully(image);
            }
            if (payload.available() != 0) {
                throw new ProtocolException("trailing bytes in frame: " + payload.available());
            }

            try {
                return ChatMessage.of(type, sender, target, text, timestamp, image);
            } catch (IllegalArgumentException ex) {
                throw new ProtocolException("invalid message: " + ex.getMessage(), ex);
            }
        } catch (EOFException ex) {
            throw new ProtocolException("truncated frame", ex);
        }
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        if (value == null) {
            out.writeInt(-1);
            return;
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > Protocol.MAX_FRAME_BYTES) {
            throw new ProtocolException("string too long: " + bytes.length);
        }
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length == -1) {
            return null;
        }
        if (length < 0 || length > Protocol.MAX_FRAME_BYTES) {
            throw new ProtocolException("bad string length: " + length);
        }
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}