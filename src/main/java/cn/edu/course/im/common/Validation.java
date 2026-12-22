package cn.edu.course.im.common;

import java.util.Set;

/**
 * 客户端和服务端共用的字段校验。
 *
 * <p>所有方法在失败时抛 IllegalArgumentException，消息文本是中文，
 * 可以直接显示给用户。服务端会把异常信息转成 LOGIN_FAIL 或 ERROR。</p>
 */
public final class Validation {

    private static final Set<String> RESERVED_NAMES = Set.of(
            Protocol.SERVER_NAME, "服务器", Protocol.ALL_USERS_LABEL, "管理员"
    );

    private Validation() {
    }

    /**
     * 校验昵称并返回去掉首尾空白后的值。
     */
    public static String validateUsername(String value) {
        if (value == null) {
            throw new IllegalArgumentException("昵称不能为空");
        }
        String name = value.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("昵称不能为空");
        }
        int length = name.codePointCount(0, name.length());
        if (length < 2 || length > 20) {
            throw new IllegalArgumentException("昵称长度应为 2–20 个字符");
        }
        for (int i = 0; i < name.length(); ) {
            int cp = name.codePointAt(i);
            if (Character.isWhitespace(cp) || Character.isISOControl(cp)) {
                throw new IllegalArgumentException("昵称不能包含空格或换行");
            }
            if (!Character.isLetterOrDigit(cp) && cp != '_' && cp != '-') {
                throw new IllegalArgumentException("昵称只能包含中文、字母、数字、下划线或短横线");
            }
            i += Character.charCount(cp);
        }
        if (RESERVED_NAMES.contains(name)) {
            throw new IllegalArgumentException("该昵称是系统保留名称");
        }
        return name;
    }

    /**
     * 校验聊天正文，保留用户原始空格和换行，只检查非空与长度。
     */
    public static void validateText(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("消息不能为空");
        }
        if (text.codePointCount(0, text.length()) > Protocol.MAX_TEXT_CHARS) {
            throw new IllegalArgumentException("消息不能超过 " + Protocol.MAX_TEXT_CHARS + " 个字符");
        }
    }

    /**
     * 目标为空时按群聊处理；否则必须是合法昵称或广播符号。
     */
    public static String normalizeTarget(String target) {
        if (target == null || target.trim().isEmpty()) {
            return Protocol.BROADCAST_TARGET;
        }
        String value = target.trim();
        if (Protocol.BROADCAST_TARGET.equals(value)) {
            return Protocol.BROADCAST_TARGET;
        }
        return validateUsername(value);
    }

    public static String safeFileName(String username) {
        String value = username == null ? "" : username.trim();
        if (value.isEmpty()) {
            return "user";
        }
        value = value.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (value.length() > 30) {
            value = value.substring(0, 30);
        }
        return value;
    }
}