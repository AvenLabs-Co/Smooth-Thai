import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Renders the bundled preview PNGs shown in the in-game font picker. The previews are generated
 * once at development time and committed, so the mod does not need to bundle the full font files
 * just to show a preview.
 *
 * <p>Usage: {@code java scripts/RenderFontPreviews.java <font-dir> <output-dir>}</p>
 *
 * <p>The output directory is
 * {@code versions/1.21.1/common/src/main/resources/assets/smooththai/textures/font_preview}.</p>
 */
public final class RenderFontPreviews {

    private static final int WIDTH = 440;
    private static final int HEIGHT = 144;

    private static final Map<String, String> DISPLAY_NAMES = new LinkedHashMap<>();

    static {
        DISPLAY_NAMES.put("noto_sans_thai", "Noto Sans Thai");
        DISPLAY_NAMES.put("sarabun", "Sarabun");
        DISPLAY_NAMES.put("prompt", "Prompt");
        DISPLAY_NAMES.put("kanit", "Kanit");
        DISPLAY_NAMES.put("ibm_plex_sans_thai", "IBM Plex Sans Thai");
        DISPLAY_NAMES.put("mitr", "Mitr");
        DISPLAY_NAMES.put("mali", "Mali");
        DISPLAY_NAMES.put("k2d", "K2D");
        DISPLAY_NAMES.put("niramit", "Niramit");
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: java RenderFontPreviews.java <font-dir> <output-dir>");
            System.exit(1);
        }
        Path fontDir = Path.of(args[0]);
        Path outputDir = Path.of(args[1]);
        Files.createDirectories(outputDir);

        for (Map.Entry<String, String> entry : DISPLAY_NAMES.entrySet()) {
            String id = entry.getKey();
            Path ttf = fontDir.resolve(id + ".ttf");
            if (!Files.isRegularFile(ttf)) {
                throw new IllegalStateException("Missing font file: " + ttf);
            }
            BufferedImage image = render(ttf.toFile(), entry.getValue());
            Path out = outputDir.resolve(id + ".png");
            ImageIO.write(image, "png", out.toFile());
            System.out.println("Wrote " + out + " (" + Files.size(out) + " bytes)");
        }
    }

    private static BufferedImage render(File ttf, String displayName) throws Exception {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            // Panel background and border.
            g.setColor(new Color(0x1E1E2E));
            g.fillRoundRect(0, 0, WIDTH, HEIGHT, 12, 12);
            g.setColor(new Color(0x45475A));
            g.drawRoundRect(0, 0, WIDTH - 1, HEIGHT - 1, 12, 12);

            Font base = Font.createFont(Font.TRUETYPE_FONT, ttf);

            g.setFont(base.deriveFont(Font.BOLD, 16f));
            g.setColor(new Color(0x89B4FA));
            g.drawString(displayName, 16, 26);

            drawFitted(g, base, "สวัสดีครับ ยินดีต้อนรับสู่ Minecraft", 16, 66, 26f, 16f, new Color(0xFFFFFF));

            drawFitted(g, base, "ภาษาไทย อ่านง่าย สวยงาม ๑๒๓๔๕๖๗๘๙๐", 16, 98, 21f, 14f, new Color(0xCDD6F4));

            drawFitted(g, base, "ก ข ค ฆ ง จ ฉ ช ซ ฌ ญ ฎ ฏ ฐ ฑ ฒ ณ", 16, 126, 17f, 12f, new Color(0xA6ADC8));
        } finally {
            g.dispose();
        }
        return image;
    }

    /** Draws {@code text} at the largest size (between {@code maxSize} and {@code minSize}) that fits. */
    private static void drawFitted(Graphics2D g, Font base, String text, int x, int baseline,
                                   float maxSize, float minSize, Color color) {
        float size = maxSize;
        Font font = base.deriveFont(size);
        while (size > minSize && g.getFontMetrics(font).stringWidth(text) > WIDTH - 32) {
            size -= 0.5f;
            font = base.deriveFont(size);
        }
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x, baseline);
    }
}
