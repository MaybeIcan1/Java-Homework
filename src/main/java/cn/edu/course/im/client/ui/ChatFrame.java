package cn.edu.course.im.client.ui;

import cn.edu.course.im.client.ChatClient;
import cn.edu.course.im.client.ClientEventListener;
import cn.edu.course.im.common.ChatMessage;
import cn.edu.course.im.common.MessageType;
import cn.edu.course.im.common.Protocol;

import javax.swing.*;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;

/**
 * 迭代周期：
 * M3 的聊天窗口基础版：只有聊天区和输入区，固定发群聊。
 * M4 会加入在线列表和私聊，M5 会加入图片。
 */
public final class ChatFrame extends BaseFrame implements ClientEventListener {

    private final ChatClient client;
    private final JTextPane messagePane = new JTextPane();
    private final JTextArea inputArea = new JTextArea(3, 40);
    private final JButton sendButton = new JButton("发送");
    private final JLabel statusLabel = new JLabel("已连接");

    //M4新增列表
    private final DefaultListModel<String> userModel = new DefaultListModel<>();
    private final JList<String> userList = new JList<>(userModel);
    private final JLabel targetLabel = new JLabel("发送给：所有人");

    private StyledDocument document;
    private boolean closing;

    public ChatFrame(ChatClient client) {
        super("即时消息软件 - " + client.getUsername(), 760, 560);
        this.client = client;
        installCloseHandler(this::closeApp);
    }

    @Override
    protected void initUI() {
        messagePane.setEditable(false);
        messagePane.setFont(BaseFrame.UI_FONT);
        messagePane.setBackground(Color.WHITE);
        messagePane.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        document = messagePane.getStyledDocument();

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(10, 14, 8, 14));

        JLabel title = new JLabel("即时消息软件");
        title.setFont(new Font("Microsoft YaHei", Font.BOLD, 18));
        JLabel me = new JLabel("当前用户：" + client.getUsername());
        me.setFont(BaseFrame.UI_FONT);
        top.add(title, BorderLayout.WEST);
        top.add(me, BorderLayout.EAST);

        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(BaseFrame.UI_FONT);
        JScrollPane inputScroll = new JScrollPane(inputArea);

        sendButton.setFont(BaseFrame.UI_FONT);
        sendButton.setPreferredSize(new java.awt.Dimension(90, 32));

        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(sendButton, BorderLayout.NORTH);

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setOpaque(false);
        inputRow.add(inputScroll, BorderLayout.CENTER);
        inputRow.add(actions, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        bottom.add(inputRow, BorderLayout.CENTER);
        statusLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        statusLabel.setForeground(new Color(90, 95, 105));
        bottom.add(statusLabel, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BaseFrame.BACKGROUND);
        root.add(top, BorderLayout.NORTH);
        JPanel left = new JPanel(new BorderLayout(0, 6));
        left.setOpaque(false);
        left.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
        JLabel onlineLabel = new JLabel("在线用户");
        onlineLabel.setFont(new Font("Microsoft YaHei", Font.BOLD, 13));
        left.add(onlineLabel, BorderLayout.NORTH);

        userModel.addElement(Protocol.ALL_USERS_LABEL);
        userList.setFont(BaseFrame.UI_FONT);
        userList.setFixedCellHeight(28);
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setSelectedIndex(0);
        JScrollPane userScroll = new JScrollPane(userList);
        userScroll.setPreferredSize(new Dimension(170, 0));
        left.add(userScroll, BorderLayout.CENTER);

        JScrollPane messageScroll = new JScrollPane(messagePane);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, messageScroll);
        split.setDividerLocation(170);
        split.setResizeWeight(0);
        split.setBorder(null);
        root.add(split, BorderLayout.CENTER);

        userList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateTargetLabel();
            }
        });
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(sendButton);

        sendButton.addActionListener(e -> sendCurrentText());
        inputArea.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send-message");
        inputArea.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
                InputEvent.SHIFT_DOWN_MASK), "insert-break");
        inputArea.getActionMap().put("send-message", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendCurrentText();
            }
        });
        JPanel statusRow = new JPanel(new BorderLayout());
        statusRow.setOpaque(false);
        targetLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        targetLabel.setForeground(new Color(70, 100, 150));
        statusRow.add(targetLabel, BorderLayout.WEST);
        statusRow.add(statusLabel, BorderLayout.EAST);
        bottom.add(statusRow, BorderLayout.SOUTH);
    }

    private void sendCurrentText() {
        if (closing) {
            return;
        }
        String text = inputArea.getText();
        try {
            String target = currentTarget();
            client.sendText(target, text);
            inputArea.setText("");
            statusLabel.setText("已发送");
        } catch (IllegalArgumentException ex) {
            statusLabel.setText(ex.getMessage());
        } catch (IOException ex) {
            statusLabel.setText("发送失败");
            appendSystem("发送失败：" + ex.getMessage());
        }
    }

    private String currentTarget() {
        String selected = userList.getSelectedValue();
        if (selected == null || Protocol.ALL_USERS_LABEL.equals(selected)) {
            return Protocol.BROADCAST_TARGET;
        }
        return selected;
    }

    private void updateTargetLabel() {
        String target = currentTarget();
        if (Protocol.BROADCAST_TARGET.equals(target)) {
            targetLabel.setText("发送给：所有人");
        } else {
            targetLabel.setText("发送给：" + target + "（私聊）");
        }
    }
    @Override
    public void onMessage(ChatMessage message) {
        if (closing) {
            return;
        }
        MessageType type = message.getType();
        if (type == MessageType.TEXT) {
            appendLine(message.getSender() + "：" + message.getText());
        } else if (type == MessageType.SYSTEM) {
            appendSystem(message.getText());
        }  else if (type == MessageType.USER_LIST) {
        updateUsers(message.getText());
        } else if (type == MessageType.ERROR) {
            appendSystem("错误：" + message.getText());
        }
    }
    private void updateUsers(String text) {
        String selected = userList.getSelectedValue();

        userModel.clear();
        userModel.addElement(Protocol.ALL_USERS_LABEL);

        if (text != null && !text.isBlank()) {
            for (String name : text.split("\\R")) {
                String value = name.trim();
                if (!value.isEmpty()
                        && !value.equals(client.getUsername())
                        && !value.equals(Protocol.ALL_USERS_LABEL)) {
                    userModel.addElement(value);
                }
            }
        }

        int index = selected == null ? 0 : userModel.indexOf(selected);
        userList.setSelectedIndex(index >= 0 ? index : 0);
        updateTargetLabel();
    }
    @Override
    public void onDisconnected(String reason) {
        if (closing) {
            return;
        }
        statusLabel.setForeground(new Color(160, 60, 60));
        statusLabel.setText("连接已断开");
        sendButton.setEnabled(false);
        inputArea.setEnabled(false);
        appendSystem("连接已断开：" + reason);
    }

    private void appendLine(String text) {
        try {
            document.insertString(document.getLength(), text + "\n", null);
            messagePane.setCaretPosition(document.getLength());
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void appendSystem(String text) {
        appendLine("[系统] " + text);
    }

    private void closeApp() {
        if (closing) {
            return;
        }
        closing = true;
        client.logout();
        dispose();
        System.exit(0);
    }
}