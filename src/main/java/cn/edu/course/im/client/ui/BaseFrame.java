package cn.edu.course.im.client.ui;

import javax.swing.JFrame;
import javax.swing.JLabel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * 所有窗口的基类：统一字体、背景、大小和关闭事件。
 *
 * <p>模板方法：子类实现 initUI()，showFrame() 负责调用并显示。
 * 这样 LoginFrame 和 ChatFrame 可以复用窗口初始化流程。</p>
 */
public abstract class BaseFrame extends JFrame {

    public static final Font UI_FONT = new Font("Microsoft YaHei", Font.PLAIN, 14);
    public static final Color BACKGROUND = new Color(245, 246, 248);

    private boolean initialized;

    protected BaseFrame(String title, int width, int height) {
        super(title);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(width, height);
        setMinimumSize(new Dimension(Math.min(width, 640), Math.min(height, 420)));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BACKGROUND);
    }

    protected abstract void initUI();

    public final void showFrame() {
        if (!initialized) {
            initUI();
            initialized = true;
        }
        setLocationRelativeTo(null);
        setVisible(true);
    }

    protected void installCloseHandler(Runnable action) {
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                action.run();
            }
        });
    }

    protected static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UI_FONT);
        return label;
    }
}