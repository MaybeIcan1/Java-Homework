package cn.edu.course.im.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 服务端程序日志。
 *
 * <p>日志写到 runtime/server/server-日期.log，同时打印到控制台。
 * 多个客户端线程会同时调用，因此写文件必须加锁；日志失败不能影响聊天。</p>
 */
public final class ServerLog {
    private  final static DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private  final static Path DIR = Path.of("runtime","server");
    private static final Object LOCK = new Object();

    private ServerLog() {}
    private static void write(String level, String event, String detail, Throwable error) {
        String thread = Thread.currentThread().getName();
        String line = TIME.format(LocalDateTime.now())
                + " [" + level + "] [" + thread + "] [" + event + "] "
                + oneLine(detail);
        if (error != null) {
            line += " error=" + error.getClass().getSimpleName()
                    + ":" + oneLine(error.getMessage());
        }
        synchronized (LOCK) {
            try {
                Files.createDirectories(DIR);
                Path file = DIR.resolve("server-" + LocalDate.now() + ".log");
                Files.writeString(file,
                        line + System.lineSeparator(),
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND);
            } catch (IOException ex) {
                System.err.println("[ServerLog] write failed: " + ex.getMessage());
            }
        }
        System.out.println(line);
    }
    private static String oneLine(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\n', ' ').replace('\r', ' ');
    }

    public static void info(String event, String detail) {
        write("INFO ", event, detail, null);
    }
    public static void warn(String event, String detail) {
        write("WARN ", event, detail, null);
    }
    public static void error(String event, String detail, Throwable error) {
        write("ERROR", event, detail, error);
    }
}
