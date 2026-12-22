package cn.edu.course.im;

import cn.edu.course.im.common.Protocol;

import javax.imageio.ImageIO;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * M0 环境自检程序。
 *
 * <p>这个类不属于最终聊天功能，只用来确认 JDK、Maven、Swing、图片编解码和端口是否可用。
 * 运行方式：双击 check-env.bat，或在项目根目录执行
 * {@code mvn -q compile exec:java -Dexec.mainClass=cn.edu.course.im.EnvironmentCheck}。</p>
 */
public final class EnvironmentCheck {

    private EnvironmentCheck() {
    }

    public static void main(String[] args) {
        System.out.println("=== Java IM Course Design / Environment Check ===");
        System.out.println("java.version      : " + System.getProperty("java.version"));
        System.out.println("java.vendor       : " + System.getProperty("java.vendor"));
        System.out.println("java.home         : " + System.getProperty("java.home"));
        System.out.println("os.name           : " + System.getProperty("os.name"));
        System.out.println("file.encoding     : " + System.getProperty("file.encoding"));
        System.out.println("stdout.encoding   : " + System.getProperty("stdout.encoding"));
        System.out.println("default charset   : " + Charset.defaultCharset());
        System.out.println("working directory : " + Path.of("").toAbsolutePath());
        System.out.println("headless          : " + GraphicsEnvironment.isHeadless());

        int javaMajor = parseJavaMajor(System.getProperty("java.version"));
        System.out.println("Java >= 17        : " + (javaMajor >= 17 ? "OK" : "FAIL, current=" + javaMajor));

        boolean swingReady = !GraphicsEnvironment.isHeadless();
        System.out.println("Swing available   : " + (swingReady ? "OK" : "FAIL (headless environment)"));

        String[] formats = ImageIO.getWriterFormatNames();
        boolean hasJpg = Arrays.stream(formats).anyMatch(s -> s.equalsIgnoreCase("jpg") || s.equalsIgnoreCase("jpeg"));
        boolean hasPng = Arrays.stream(formats).anyMatch(s -> s.equalsIgnoreCase("png"));
        System.out.println("ImageIO jpg/png   : " + (hasJpg && hasPng ? "OK" : "CHECK (jpg=" + hasJpg + ", png=" + hasPng + ")"));

        System.out.println("protocol port     : " + Protocol.DEFAULT_PORT + " -> " + portState(Protocol.DEFAULT_PORT));
        System.out.println("local address     : " + localAddress());

        boolean basicOk = javaMajor >= 17 && swingReady && hasJpg && hasPng;
        System.out.println();
        System.out.println(basicOk
                ? "RESULT: BASIC OK. You can start Milestone 1."
                : "RESULT: CHECK FAILED. Fix the FAIL/CHECK lines before writing code.");
        System.out.println("Note: if the port is IN USE, change Protocol.DEFAULT_PORT or close the occupying program.");
    }

    private static int parseJavaMajor(String version) {
        String first = version.split("[.\\-+]")[0];
        try {
            int value = Integer.parseInt(first);
            return value == 1 ? 8 : value;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static String portState(int port) {
        try (ServerSocket ignored = new ServerSocket(port)) {
            return "AVAILABLE";
        } catch (IOException ex) {
            return "IN USE (" + ex.getMessage() + ")";
        }
    }

    private static String localAddress() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (IOException ex) {
            return "unknown (" + ex.getMessage() + ")";
        }
    }
}
