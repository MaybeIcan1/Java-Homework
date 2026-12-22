package cn.edu.course.im.client.ui;

import cn.edu.course.im.client.ImageProcessor;
import cn.edu.course.im.common.ChatMessage;

import javax.swing.ImageIcon;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 聊天区渲染：文字、图片、系统提示统一从这里进入 StyledDocument。
 * 所有方法都必须在 EDT 调用（ChatClient 已用 invokeLater 保证）。
 */
public final class MessageRenderer {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String FONT = "Microsoft YaHei";

    private MessageRenderer() {
    }

    public static void appendText(JTextPane pane, ChatMessage message) {
        StyledDocument document = pane.getStyledDocument();
        insert(document, "[" + time(message.getTimestamp()) + "] ",
                new Color(130, 135, 145), false, false, 12);

        boolean privateMessage = message.isPrivate();
        String prefix = privateMessage
                ? "私聊 " + message.getSender() + " → " + message.getTarget() + "："
                : message.getSender() + "：";
        insert(document, prefix, new Color(32, 82, 160), true, false, 14);
        insert(document, message.getText() + "\n", new Color(45, 48, 52),
                false, false, 14);
        scrollToEnd(pane);
    }

    public static void appendImage(JTextPane pane, ChatMessage message) {
        StyledDocument document = pane.getStyledDocument();
        insert(document, "[" + time(message.getTimestamp()) + "] ",
                new Color(130, 135, 145), false, false, 12);

        String prefix = message.isPrivate()
                ? "私聊 " + message.getSender() + " → " + message.getTarget()
                : message.getSender();
        insert(document, prefix, new Color(32, 82, 160), true, false, 14);

        String caption = message.getText() == null || message.getText().isBlank()
                ? "图片" : message.getText();
        insert(document, " 发送了图片：" + caption + "\n", new Color(45, 48, 52),
                false, false, 14);

        BufferedImage display = ImageProcessor.toDisplayImage(
                message.getImageData(), 320, 240);
        if (display == null) {
            insert(document, "[图片无法显示或格式损坏]\n",
                    new Color(170, 50, 50), false, true, 13);
        } else {
            SimpleAttributeSet iconStyle = new SimpleAttributeSet();
            StyleConstants.setIcon(iconStyle, new ImageIcon(display));
            try {
                document.insertString(document.getLength(), " ", iconStyle);
                document.insertString(document.getLength(), "\n", null);
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
        }
        scrollToEnd(pane);
    }

    public static void appendSystem(JTextPane pane, String text) {
        StyledDocument document = pane.getStyledDocument();
        insert(document, "[" + time(System.currentTimeMillis()) + "] 系统：" + text + "\n",
                new Color(110, 115, 125), false, true, 13);
        scrollToEnd(pane);
    }

    public static void appendError(JTextPane pane, String text) {
        StyledDocument document = pane.getStyledDocument();
        insert(document, "[" + time(System.currentTimeMillis()) + "] 错误：" + text + "\n",
                new Color(170, 50, 50), false, false, 13);
        scrollToEnd(pane);
    }

    private static void insert(StyledDocument document, String text, Color color,
                               boolean bold, boolean italic, int size) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, FONT);
        StyleConstants.setFontSize(style, size);
        StyleConstants.setForeground(style, color);
        StyleConstants.setBold(style, bold);
        StyleConstants.setItalic(style, italic);
        try {
            document.insertString(document.getLength(), text, style);
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String time(long timestamp) {
        return TIME.format(Instant.ofEpochMilli(timestamp)
                .atZone(ZoneId.systemDefault()));
    }

    private static void scrollToEnd(JTextPane pane) {
        pane.setCaretPosition(pane.getStyledDocument().getLength());
    }
}