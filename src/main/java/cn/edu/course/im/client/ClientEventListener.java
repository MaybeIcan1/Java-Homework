package cn.edu.course.im.client;

import cn.edu.course.im.common.ChatMessage;

/**
 * 网络层不直接依赖 Swing 组件，只通过这个接口通知 UI。
 * ChatClient 的接收线程会用 SwingUtilities.invokeLater 保证回调在 EDT。
 */
public interface ClientEventListener {

    void onMessage(ChatMessage message);

    void onDisconnected(String reason);
}