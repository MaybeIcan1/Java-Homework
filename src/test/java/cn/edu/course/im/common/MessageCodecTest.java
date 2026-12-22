package cn.edu.course.im.common;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageCodecTest {

    @Test
    void textRoundTripKeepsAllFields() throws Exception {
        ChatMessage original = ChatMessage.text("小明", "小红", "晚上好，世界！");
        ChatMessage decoded = roundTrip(original);

        assertEquals(MessageType.TEXT, decoded.getType());
        assertEquals("小明", decoded.getSender());
        assertEquals("小红", decoded.getTarget());
        assertEquals("晚上好，世界！", decoded.getText());
        assertEquals(original.getTimestamp(), decoded.getTimestamp());
        assertEquals(false, decoded.hasImage());
    }

    @Test
    void imageRoundTripKeepsBytes() throws Exception {
        byte[] image = new byte[]{1, 2, 3, 4, 5, (byte) 0xFF};
        ChatMessage original = ChatMessage.image("小明", "*", "cat.jpg", image);
        ChatMessage decoded = roundTrip(original);

        assertEquals(MessageType.IMAGE, decoded.getType());
        assertEquals("cat.jpg", decoded.getText());
        assertTrue(decoded.hasImage());
        assertArrayEquals(image, decoded.getImageData());
    }

    @Test
    void imageBytesAreDefensivelyCopied() {
        byte[] image = new byte[]{10, 20, 30};
        ChatMessage message = ChatMessage.image("小明", "*", "x.png", image);
        image[0] = 99;

        assertEquals(10, message.getImageData()[0]);
    }

    @Test
    void badMagicIsRejected() throws Exception {
        byte[] frame = encode(ChatMessage.text("a1", "hello"));
        frame[4] = 0; // magic 的第一个字节

        assertThrows(ProtocolException.class, () -> decode(frame));
    }

    @Test
    void oversizedFrameLengthIsRejected() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            out.writeInt(Protocol.MAX_FRAME_BYTES + 1);
        }

        assertThrows(ProtocolException.class, () -> decode(buffer.toByteArray()));
    }

    @Test
    void tooLargeImageIsRejectedBeforeSending() {
        byte[] image = new byte[Protocol.MAX_IMAGE_BYTES + 1];
        assertThrows(IllegalArgumentException.class,
                () -> ChatMessage.image("小明", "*", "big.jpg", image));
    }

    @Test
    void emptyImageIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> ChatMessage.image("小明", "*", "empty.png", new byte[0]));
    }

    @Test
    void usernameValidationWorks() {
        assertEquals("小明", Validation.validateUsername("  小明  "));
        assertThrows(IllegalArgumentException.class, () -> Validation.validateUsername("a"));
        assertThrows(IllegalArgumentException.class, () -> Validation.validateUsername("小 明"));
        assertThrows(IllegalArgumentException.class, () -> Validation.validateUsername("系统"));
    }

    private ChatMessage roundTrip(ChatMessage message) throws IOException {
        return decode(encode(message));
    }

    private byte[] encode(ChatMessage message) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            MessageCodec.writeFrame(out, message);
        }
        return buffer.toByteArray();
    }

    private ChatMessage decode(byte[] frame) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(frame))) {
            return MessageCodec.readFrame(in);
        }
    }
}