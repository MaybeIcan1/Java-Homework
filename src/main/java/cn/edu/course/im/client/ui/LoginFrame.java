package cn.edu.course.im.client.ui;

import cn.edu.course.im.client.ChatClient;
import cn.edu.course.im.common.Protocol;
import cn.edu.course.im.common.Validation;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.concurrent.ExecutionException;

/**
 * 登录窗口。
 *
 * <p>连接和登录放在 SwingWorker 中执行，避免服务端未启动时窗口“未响应”。</p>
 */
public final class LoginFrame extends BaseFrame {

    private final JTextField hostField = new JTextField(Protocol.DEFAULT_HOST, 16);
    private final JTextField portField = new JTextField(String.valueOf(Protocol.DEFAULT_PORT), 6);
    private final JTextField nameField = new JTextField(16);
    private final JButton connectButton = new JButton("连接");
    private final JLabel statusLabel = new JLabel("未连接");

    private boolean connecting;

    public LoginFrame() {
        super("即时消息软件 - 登录", 440, 340);
        installCloseHandler(() -> System.exit(0));
    }

    @Override
    protected void initUI() {
        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBorder(javax.swing.BorderFactory.createEmptyBorder(26, 32, 22, 32));
        root.setBackground(BaseFrame.BACKGROUND);

        JPanel titlePanel = new JPanel();
        titlePanel.setOpaque(false);
        titlePanel.setLayout(new BoxLayout(titlePanel, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("即时消息软件");
        title.setFont(new Font("Microsoft YaHei", Font.BOLD, 24));
        title.setForeground(new Color(32, 52, 88));

        JLabel subtitle = new JLabel("Java Swing + TCP Socket 课程设计");
        subtitle.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        subtitle.setForeground(new Color(110, 115, 125));

        titlePanel.add(title);
        titlePanel.add(Box.createVerticalStrut(4));
        titlePanel.add(subtitle);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(row("服务器", hostField));
        form.add(Box.createVerticalStrut(8));
        form.add(row("端口", portField));
        form.add(Box.createVerticalStrut(8));
        form.add(row("昵称", nameField));

        JPanel bottom = new JPanel(new BorderLayout(10, 0));
        bottom.setOpaque(false);
        connectButton.setPreferredSize(new Dimension(110, 34));
        connectButton.setFont(BaseFrame.UI_FONT);
        statusLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        statusLabel.setForeground(new Color(110, 115, 125));
        bottom.add(connectButton, BorderLayout.WEST);
        bottom.add(statusLabel, BorderLayout.CENTER);

        root.add(titlePanel, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(connectButton);
        setResizable(false);

        connectButton.addActionListener(e -> connect());
        nameField.addActionListener(e -> connect());
    }

    private JPanel row(String text, JTextField field) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

        JLabel label = new JLabel(text);
        label.setFont(BaseFrame.UI_FONT);
        label.setPreferredSize(new Dimension(64, 28));

        field.setFont(BaseFrame.UI_FONT);
        row.add(label, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        return row;
    }

    private void connect() {
        if (connecting) {
            return;
        }
        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            statusLabel.setText("服务器地址不能为空");
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("out of range");
            }
        } catch (NumberFormatException ex) {
            statusLabel.setText("端口应为 1–65535");
            return;
        }

        String username;
        try {
            username = Validation.validateUsername(nameField.getText());
        } catch (IllegalArgumentException ex) {
            statusLabel.setText(ex.getMessage());
            return;
        }

        connecting = true;
        connectButton.setEnabled(false);
        hostField.setEnabled(false);
        portField.setEnabled(false);
        nameField.setEnabled(false);
        statusLabel.setForeground(new Color(32, 90, 170));
        statusLabel.setText("连接中…");

        new SwingWorker<ChatClient, Void>() {
            @Override
            protected ChatClient doInBackground() throws Exception {
                ChatClient client = new ChatClient(host, port);
                client.connectAndLogin(username);
                return client;
            }

            @Override
            protected void done() {
                try {
                    ChatClient client = get();
                    ChatFrame frame = new ChatFrame(client);
                    frame.showFrame();
                    client.startReceiver(frame);
                    dispose();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    resetControls("连接已取消");
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String message = cause == null ? "未知错误"
                            : (cause.getMessage() == null ? cause.toString() : cause.getMessage());
                    resetControls("连接失败");
                    JOptionPane.showMessageDialog(LoginFrame.this,
                            "连接失败：\n" + message,
                            "连接失败", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void resetControls(String status) {
        connecting = false;
        connectButton.setEnabled(true);
        hostField.setEnabled(true);
        portField.setEnabled(true);
        nameField.setEnabled(true);
        statusLabel.setForeground(new Color(160, 60, 60));
        statusLabel.setText(status);
    }
}