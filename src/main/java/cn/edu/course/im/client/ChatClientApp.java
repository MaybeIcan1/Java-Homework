package cn.edu.course.im.client;

import cn.edu.course.im.client.ui.LoginFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * 客户端启动入口：所有 Swing 组件都在 EDT 中创建。
 */
public final class ChatClientApp {

    private ChatClientApp() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // 系统外观失败时退回 Java 默认外观
            }
            LoginFrame frame = new LoginFrame();
            frame.showFrame();
        });
    }
}