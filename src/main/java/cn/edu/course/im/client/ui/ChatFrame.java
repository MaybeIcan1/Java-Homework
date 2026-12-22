package cn.edu.course.im.client.ui;

import cn.edu.course.im.client.ChatClient;
import cn.edu.course.im.client.ClientEventListener;
import cn.edu.course.im.client.ImageProcessor;
import cn.edu.course.im.common.ChatMessage;
import cn.edu.course.im.common.MessageType;
import cn.edu.course.im.common.Protocol;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * 聊天主窗口。
 *
 * <p>所有网络回调都由 ChatClient 切回 EDT 再进入这里；
 * 图片压缩放在 SwingWorker 中，避免卡住界面。</p>
 */
public final class ChatFrame extends BaseFrame implements ClientEventListener {

    private final ChatClient client;
    private final DefaultListModel<String> userModel = new DefaultListModel<>();
    private final JList<String> userList = new JList<>(userModel);
    private final JTabbedPane chatTabs = new JTabbedPane();
    private final Map<String, JTextPane> conversationPanes = new HashMap<>();
    private final Map<String, JScrollPane> conversationScrolls = new HashMap<>();
    private final List<String> conversationKeys = new ArrayList<>();
    private final JTextArea inputArea = new JTextArea(3, 40);
    private final JButton sendButton = new JButton("发送");
    private final JButton imageButton = new JButton("图片");
    private final JLabel statusLabel = new JLabel("已连接");
    private final JLabel targetLabel = new JLabel("发送给：所有人");

    private static final String GROUP_KEY = Protocol.BROADCAST_TARGET;
    private JTextPane groupPane;
    private boolean closing;
    private boolean connected = true;
    private boolean busy;
    private boolean updatingUserList;

    public ChatFrame(ChatClient client) {
        super("即时消息软件 - " + client.getUsername(), 960, 680);
        this.client = client;
        installCloseHandler(this::closeApp);
    }

    @Override
    protected void initUI() {
        groupPane = createMessagePane();
        addConversation(GROUP_KEY, "群聊", groupPane);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(10, 14, 8, 14));

        JLabel title = new JLabel("即时消息软件");
        title.setFont(new Font("Microsoft YaHei", Font.BOLD, 18));
        JLabel me = new JLabel("当前用户：" + client.getUsername());
        me.setFont(BaseFrame.UI_FONT);
        top.add(title, BorderLayout.WEST);
        top.add(me, BorderLayout.EAST);

        JPanel left = buildUserPanel();
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, chatTabs);
        split.setDividerLocation(170);
        split.setResizeWeight(0);
        split.setBorder(null);

        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(BaseFrame.UI_FONT);
        JScrollPane inputScroll = new JScrollPane(inputArea);

        sendButton.setFont(BaseFrame.UI_FONT);
        imageButton.setFont(BaseFrame.UI_FONT);
        JPanel actions = new JPanel(new GridLayout(2, 1, 0, 6));
        actions.setOpaque(false);
        actions.add(imageButton);
        actions.add(sendButton);

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setOpaque(false);
        inputRow.add(inputScroll, BorderLayout.CENTER);
        inputRow.add(actions, BorderLayout.EAST);

        targetLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        targetLabel.setForeground(new Color(70, 100, 150));
        statusLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        statusLabel.setForeground(new Color(90, 95, 105));

        JPanel statusRow = new JPanel(new BorderLayout());
        statusRow.setOpaque(false);
        statusRow.add(targetLabel, BorderLayout.WEST);
        statusRow.add(statusLabel, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        bottom.add(inputRow, BorderLayout.CENTER);
        bottom.add(statusRow, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BaseFrame.BACKGROUND);
        root.add(top, BorderLayout.NORTH);
        root.add(split, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(sendButton);

        userList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || updatingUserList) {
                return;
            }
            String selected = userList.getSelectedValue();
            if (selected == null || Protocol.ALL_USERS_LABEL.equals(selected)) {
                selectConversation(GROUP_KEY);
            } else {
                ensurePrivateConversation(selected);
                selectConversation(selected);
            }
            updateTargetLabel();
        });
        chatTabs.addChangeListener(e -> updateTargetLabel());
        sendButton.addActionListener(e -> sendCurrentText());
        imageButton.addActionListener(e -> chooseImage());

        inputArea.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send-message");
        inputArea.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
                InputEvent.SHIFT_DOWN_MASK), "insert-break");
        inputArea.getActionMap().put("send-message", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendCurrentText();
            }
        });

        updateTargetLabel();
        setInputEnabled(true);
    }

    private JTextPane createMessagePane() {
        JTextPane pane = new JTextPane();
        pane.setEditable(false);
        pane.setFont(BaseFrame.UI_FONT);
        pane.setBackground(Color.WHITE);
        pane.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        return pane;
    }

    private void addConversation(String key, String title, JTextPane pane) {
        JScrollPane scroll = new JScrollPane(pane);
        conversationPanes.put(key, pane);
        conversationScrolls.put(key, scroll);
        conversationKeys.add(key);
        chatTabs.addTab(title, scroll);
    }

    private JTextPane ensurePrivateConversation(String peer) {
        JTextPane existing = conversationPanes.get(peer);
        if (existing != null) {
            return existing;
        }
        JTextPane pane = createMessagePane();
        addConversation(peer, "私聊 - " + peer, pane);
        return pane;
    }

    private void selectConversation(String key) {
        JScrollPane scroll = conversationScrolls.get(key);
        if (scroll != null) {
            chatTabs.setSelectedComponent(scroll);
        }
    }

    private String currentConversationKey() {
        int index = chatTabs.getSelectedIndex();
        if (index < 0 || index >= conversationKeys.size()) {
            return GROUP_KEY;
        }
        return conversationKeys.get(index);
    }

    private JTextPane currentPane() {
        JTextPane pane = conversationPanes.get(currentConversationKey());
        return pane == null ? groupPane : pane;
    }

    private JTextPane paneForTarget(String target) {
        if (GROUP_KEY.equals(target)) {
            return groupPane;
        }
        return ensurePrivateConversation(target);
    }

    private String conversationKey(ChatMessage message) {
        if (!message.isPrivate()) {
            return GROUP_KEY;
        }
        String self = client.getUsername();
        if (self.equals(message.getSender())) {
            return message.getTarget();
        }
        return message.getSender();
    }

    private JPanel buildUserPanel() {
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
        userScroll.setPreferredSize(new Dimension(160, 0));
        left.add(userScroll, BorderLayout.CENTER);
        return left;
    }

    private void sendCurrentText() {
        if (closing || busy || !connected) {
            return;
        }
        String text = inputArea.getText();
        try {
            client.sendText(currentTarget(), text);
            inputArea.setText("");
            statusLabel.setForeground(new Color(70, 110, 80));
            statusLabel.setText("已发送");
        } catch (IllegalArgumentException ex) {
            statusLabel.setForeground(new Color(160, 60, 60));
            statusLabel.setText(ex.getMessage());
        } catch (IOException ex) {
            statusLabel.setForeground(new Color(160, 60, 60));
            statusLabel.setText("发送失败");
            MessageRenderer.appendError(currentPane(), ex.getMessage());
        }
    }

    private void chooseImage() {
        if (closing || busy || !connected) {
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择要发送的图片");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(
                "图片文件 (*.jpg, *.jpeg, *.png)", "jpg", "jpeg", "png"));

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        String target = currentTarget();
        final JTextPane targetPane = paneForTarget(target);
        String typedCaption = inputArea.getText().trim();
        final String caption = typedCaption.isEmpty() ? file.getName() : typedCaption;

        setBusy(true, "正在处理图片…");
        new SwingWorker<byte[], Void>() {
            @Override
            protected byte[] doInBackground() throws Exception {
                return ImageProcessor.prepare(file);
            }

            @Override
            protected void done() {
                try {
                    byte[] data = get();
                    client.sendImage(target, caption, data);
                    inputArea.setText("");
                    setBusy(false, "图片已发送");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setBusy(false, "已取消");
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String message = cause == null ? "图片处理失败"
                            : (cause.getMessage() == null ? cause.toString() : cause.getMessage());
                    setBusy(false, "图片处理失败");
                    MessageRenderer.appendError(targetPane, message);
                } catch (IllegalArgumentException ex) {
                    setBusy(false, "图片参数不合法");
                    MessageRenderer.appendError(targetPane, ex.getMessage());
                } catch (IOException ex) {
                    connected = false;
                    setInputEnabled(false);
                    statusLabel.setForeground(new Color(160, 60, 60));
                    statusLabel.setText("图片发送失败");
                    MessageRenderer.appendError(targetPane, ex.getMessage());
                }
            }
        }.execute();
    }

    private void setBusy(boolean value, String status) {
        busy = value;
        sendButton.setEnabled(!value && connected);
        imageButton.setEnabled(!value && connected);
        inputArea.setEnabled(!value && connected);
        userList.setEnabled(!value && connected);
        if (status != null) {
            statusLabel.setText(status);
        }
    }

    private void setInputEnabled(boolean enabled) {
        sendButton.setEnabled(enabled);
        imageButton.setEnabled(enabled);
        inputArea.setEnabled(enabled);
        userList.setEnabled(enabled);
    }

    private String currentTarget() {
        String key = currentConversationKey();
        return GROUP_KEY.equals(key) ? Protocol.BROADCAST_TARGET : key;
    }

    private void updateTargetLabel() {
        String target = currentTarget();
        if (Protocol.BROADCAST_TARGET.equals(target)) {
            targetLabel.setText("发送给：所有人");
        } else {
            targetLabel.setText("发送给：" + target + "（私聊）");
        }
    }

    private void updateUsers(String text) {
        String selected = userList.getSelectedValue();

        updatingUserList = true;
        try {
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
        } finally {
            updatingUserList = false;
        }

        if (selected != null
                && !Protocol.ALL_USERS_LABEL.equals(selected)
                && userModel.indexOf(selected) < 0) {
            selectConversation(GROUP_KEY);
        }
        updateTargetLabel();
    }

    @Override
    public void onMessage(ChatMessage message) {
        if (closing) {
            return;
        }
        switch (message.getType()) {
            case TEXT -> appendChatMessage(message, false);
            case IMAGE -> appendChatMessage(message, true);
            case SYSTEM -> MessageRenderer.appendSystem(groupPane, message.getText());
            case USER_LIST -> updateUsers(message.getText());
            case ERROR -> MessageRenderer.appendError(currentPane(), message.getText());
            default -> {
                // LOGIN_OK/LOGIN_FAIL/LOGOUT 等不在聊天窗口处理
            }
        }
    }

    private void appendChatMessage(ChatMessage message, boolean image) {
        String key = conversationKey(message);
        JTextPane pane = GROUP_KEY.equals(key)
                ? groupPane
                : ensurePrivateConversation(key);
        if (image) {
            MessageRenderer.appendImage(pane, message);
        } else {
            MessageRenderer.appendText(pane, message);
        }
    }

    @Override
    public void onDisconnected(String reason) {
        if (closing) {
            return;
        }
        connected = false;
        setInputEnabled(false);
        statusLabel.setForeground(new Color(160, 60, 60));
        statusLabel.setText("连接已断开");
        MessageRenderer.appendSystem(groupPane, "连接已断开：" + reason);
    }

    private void closeApp() {
        if (closing) {
            return;
        }
        closing = true;
        connected = false;
        setInputEnabled(false);
        client.logout();
        dispose();
        System.exit(0);
    }
}
