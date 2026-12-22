package cn.edu.course.im.client;

import cn.edu.course.im.common.Protocol;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;

/**
 * 图片读取、缩放和压缩。
 *
 * <p>发送前统一转成白底 JPEG，避免透明 PNG 变黑底；
 * 压缩后仍超过 2 MB 就继续缩小/降质，最终失败则提示用户。</p>
 */
public final class ImageProcessor {

    private static final long MAX_SOURCE_BYTES = 10L * 1024 * 1024;
    private static final int SEND_MAX_EDGE = 480;

    private ImageProcessor() {
    }

    public static byte[] prepare(File file) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("图片文件不存在");
        }
        if (file.length() > MAX_SOURCE_BYTES) {
            throw new IOException("原图超过 10 MB，请先手动压缩");
        }

        BufferedImage source = ImageIO.read(file);
        if (source == null) {
            throw new IOException("不是有效的图片文件");
        }

        BufferedImage current = scaleToFit(source, SEND_MAX_EDGE, SEND_MAX_EDGE);
        float quality = 0.85f;

        for (int attempt = 0; attempt < 5; attempt++) {
            byte[] data = encodeJpeg(current, quality);
            if (data.length <= Protocol.MAX_IMAGE_BYTES) {
                return data;
            }
            int width = Math.max(120, (int) (current.getWidth() * 0.8));
            int height = Math.max(120, (int) (current.getHeight() * 0.8));
            current = scaleToFit(current, width, height);
            quality = Math.max(0.5f, quality - 0.1f);
        }
        throw new IOException("图片压缩后仍超过 2 MB，请换一张更小的图");
    }

    public static BufferedImage toDisplayImage(byte[] data, int maxWidth, int maxHeight) {
        if (data == null || data.length == 0) {
            return null;
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null) {
                return null;
            }
            return scaleToFit(image, maxWidth, maxHeight);
        } catch (IOException ex) {
            return null;
        }
    }

    private static BufferedImage scaleToFit(BufferedImage source, int maxWidth, int maxHeight) {
        int sourceWidth = source.getWidth();
        int sourceHeight = source.getHeight();
        double scale = Math.min(1.0, Math.min(
                maxWidth / (double) sourceWidth,
                maxHeight / (double) sourceHeight));
        int width = Math.max(1, (int) Math.round(sourceWidth * scale));
        int height = Math.max(1, (int) Math.round(sourceHeight * scale));

        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = output.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, width, height);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return output;
    }

    private static byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("当前 JDK 没有 JPEG 编码器");
        }

        ImageWriter writer = writers.next();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);

            try (ImageOutputStream output = ImageIO.createImageOutputStream(buffer)) {
                if (output == null) {
                    throw new IOException("无法创建图片输出流");
                }
                writer.setOutput(output);
                writer.write(null, new IIOImage(image, null, null), param);
            }
            return buffer.toByteArray();
        } finally {
            writer.dispose();
        }
    }
}