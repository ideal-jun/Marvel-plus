package com.marvel.auth.captcha;

import com.pig4cloud.captcha.ArithmeticCaptcha;
import com.pig4cloud.captcha.SpecCaptcha;
import com.pig4cloud.captcha.base.Captcha;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.concurrent.ThreadLocalRandom;

/** Easy Captcha 生成题目和答案，字符与算式共用图片样式。 */
public final class WaveCaptcha {

    private static final int WIDTH = 160;
    private static final int HEIGHT = 60;
    // 排除 0/O、1/I/L、2/Z、5/S、6/G、8/B、9/Q，大小写只影响显示。
    private static final String ALPHABET = "347ACDEFHJKMNPRTUVWXY";
    private static final Color[] COLORS = {
        new Color(0x69E5C3), new Color(0x7725B0), new Color(0x59C9BF),
        new Color(0x46AC62), new Color(0x4774CA), new Color(0xDA6576)
    };

    private WaveCaptcha() {
    }

    public static Captcha arithmetic(int numberLength) {
        var captcha = new ArithmeticCaptcha(WIDTH, HEIGHT, 2) {
            @Override
            public boolean out(OutputStream output) {
                String text = getArithmeticString().replace("?", "").replace('x', '×').replace('-', '−');
                return render(this, text, output);
            }
        };
        captcha.setDifficulty((int) Math.pow(10, numberLength));
        return captcha;
    }

    public static Captcha characters(int length) {
        return new SpecCaptcha(WIDTH, HEIGHT, length) {
            @Override
            protected char[] alphas() {
                char[] code = new char[len];
                for (int i = 0; i < len; i++) {
                    char ch = ALPHABET.charAt(num(ALPHABET.length()));
                    code[i] = RANDOM.nextBoolean() ? ch : Character.toLowerCase(ch);
                }
                chars = new String(code);
                return code;
            }

            @Override
            public boolean out(OutputStream output) {
                return render(this, text(), output);
            }
        };
    }

    private static boolean render(Captcha captcha, String text, OutputStream output) {
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, WIDTH, HEIGHT);
            drawText(g, text);
            distortText(g, text.length());
            captcha.drawOval(2, g);
            drawWave(g);
        } finally {
            g.dispose();
        }
        try {
            return ImageIO.write(image, "png", output);
        } catch (IOException e) {
            throw new UncheckedIOException("验证码图片生成失败", e);
        }
    }

    private static void drawText(Graphics2D g, String text) {
        var random = ThreadLocalRandom.current();
        double cell = (WIDTH - 8.0) / text.length();
        var font = new Font(Font.SANS_SERIF, Font.BOLD, (int) Math.min(46, cell * 1.22));
        var origin = g.getTransform();
        int start = random.nextInt(COLORS.length);
        for (int i = 0; i < text.length(); i++) {
            var glyph = font.createGlyphVector(g.getFontRenderContext(), text.substring(i, i + 1)).getOutline();
            var transform = AffineTransform.getRotateInstance(Math.toRadians(random.nextInt(-23, 24)));
            transform.shear(random.nextDouble(-0.23, 0.23), 0);
            var shape = transform.createTransformedShape(glyph);
            var bounds = shape.getBounds2D();
            g.setColor(COLORS[(start + i) % COLORS.length]);
            // 运算符偏上，避免波浪线遮盖减号。
            int offset = switch (text.charAt(i)) {
                case '−', '+', '×', '÷' -> random.nextInt(-10, -6);
                case '=' -> random.nextInt(2, 7);
                default -> random.nextInt(-7, 8);
            };
            // W、M 等宽字符旋转后可能越过相邻字符，按实际轮廓限宽。
            double scale = Math.min(1, Math.min((cell - 2) / bounds.getWidth(), (HEIGHT - 16.0) / bounds.getHeight()));
            g.translate(4 + cell * (i + 0.5), HEIGHT / 2.0 + offset);
            g.scale(scale, scale);
            g.translate(-bounds.getCenterX(), -bounds.getCenterY());
            g.fill(shape);
            g.setTransform(origin);
        }
    }

    // 逐行错开文字的笔画，保留圆圈和波浪线原本的形状。
    private static void distortText(Graphics2D g, int length) {
        var random = ThreadLocalRandom.current();
        double phase = random.nextDouble(2 * Math.PI);
        double wavelength = random.nextDouble(42, 54);
        double amplitude = Math.min(2.2, WIDTH * 0.055 / length);
        g.setColor(Color.WHITE);
        for (int y = 0; y < HEIGHT; y++) {
            int dx = (int) Math.round(amplitude * Math.sin(2 * Math.PI * y / wavelength + phase));
            if (dx == 0) {
                continue;
            }
            g.copyArea(0, y, WIDTH, 1, dx, 0);
            g.fillRect(dx > 0 ? 0 : WIDTH + dx, y, Math.abs(dx), 1);
        }
    }

    private static void drawWave(Graphics2D g) {
        var random = ThreadLocalRandom.current();
        double phase = random.nextDouble(2 * Math.PI);
        double wavelength = random.nextDouble(50, 66);
        int center = HEIGHT / 2 + random.nextInt(2, 6);
        var path = new Path2D.Double();
        path.moveTo(0, center + 4 * Math.sin(phase));
        for (int x = 1; x <= WIDTH; x++) {
            path.lineTo(x, center + 4 * Math.sin(2 * Math.PI * x / wavelength + phase));
        }
        g.setColor(new Color(0xC5CB8D));
        g.setStroke(new BasicStroke(2.6f));
        g.draw(path);
    }
}
