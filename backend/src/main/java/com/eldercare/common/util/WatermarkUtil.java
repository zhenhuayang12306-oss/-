package com.eldercare.common.util;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 服务端抗篡改现场水印工具类（Java Graphics2D）
 * 自动等比压缩并在右下角加盖时间戳、社区网格与工单编号水印后本地落盘
 */
public final class WatermarkUtil {
    private static final int MAX_WIDTH = 1600;
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DIR_FMT = DateTimeFormatter.ofPattern("yyyy/MM");

    private WatermarkUtil() {}

    /**
     * 对上传照片加盖水印并保存到 baseDir/watermark/yyyy/MM/ 下，返回前端可访问的相对 URL (/uploads/...)
     */
    public static String saveWithWatermark(InputStream inputStream,
                                           Path baseDir,
                                           String gridLabel,
                                           String orderNo,
                                           LocalDateTime timestamp) throws IOException {
        BufferedImage src = ImageIO.read(inputStream);
        if (src == null) {
            throw new IOException("无法解析上传图片内容");
        }
        return saveBufferedImageWithWatermark(src, baseDir, gridLabel, orderNo, timestamp);
    }

    public static String saveBufferedImageWithWatermark(BufferedImage src,
                                                        Path baseDir,
                                                        String gridLabel,
                                                        String orderNo,
                                                        LocalDateTime timestamp) throws IOException {
        LocalDateTime now = timestamp != null ? timestamp : LocalDateTime.now();
        int targetW = Math.min(src.getWidth(), MAX_WIDTH);
        int targetH = (int) Math.round((double) src.getHeight() * targetW / src.getWidth());

        BufferedImage canvas = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(src, 0, 0, targetW, targetH, null);

            String line1 = "时间：" + now.format(TS_FMT);
            String line2 = "网格：" + (gridLabel != null && !gridLabel.isBlank() ? gridLabel : "智慧助老社区网格");
            String line3 = "工单：" + (orderNo != null && !orderNo.isBlank() ? orderNo : "现场履约凭证");

            int fontSize = Math.max(16, targetW / 42);
            Font font = resolveChineseFont(fontSize);
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();

            int textW = Math.max(fm.stringWidth(line1), Math.max(fm.stringWidth(line2), fm.stringWidth(line3)));
            int lineH = fm.getHeight();
            int padX = Math.max(14, fontSize / 2);
            int padY = Math.max(10, fontSize / 3);
            int boxW = textW + padX * 2;
            int boxH = lineH * 3 + padY * 2;

            int margin = Math.max(16, targetW / 50);
            int x = Math.max(8, targetW - boxW - margin);
            int y = Math.max(8, targetH - boxH - margin);

            // 半透明深色圆角底衬，确保任意背景色上文字清晰不可擦除
            g.setColor(new Color(15, 23, 42, 175));
            g.fillRoundRect(x, y, boxW, boxH, 12, 12);

            g.setColor(new Color(255, 255, 255, 245));
            int textX = x + padX;
            int baseline1 = y + padY + fm.getAscent();
            g.drawString(line1, textX, baseline1);
            g.drawString(line2, textX, baseline1 + lineH);
            g.drawString(line3, textX, baseline1 + lineH * 2);
        } finally {
            g.dispose();
        }

        String monthDir = now.format(DIR_FMT);
        Path targetDir = baseDir.resolve("watermark").resolve(monthDir);
        Files.createDirectories(targetDir);
        String filename = UUID.randomUUID().toString().replace("-", "").substring(0, 16) + ".jpg";
        Path outFile = targetDir.resolve(filename);
        ImageIO.write(canvas, "jpg", outFile.toFile());

        return "/uploads/watermark/" + monthDir + "/" + filename;
    }

    private static Font resolveChineseFont(int size) {
        String[] candidates = {"Microsoft YaHei", "SimHei", "SimSun", "PingFang SC", "Noto Sans CJK SC", Font.SANS_SERIF};
        for (String name : candidates) {
            Font f = new Font(name, Font.BOLD, size);
            if (f.canDisplay('时')) {
                return f;
            }
        }
        return new Font(Font.SANS_SERIF, Font.BOLD, size);
    }
}
