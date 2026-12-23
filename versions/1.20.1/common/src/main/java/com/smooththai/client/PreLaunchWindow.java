package com.smooththai.client;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Window shown by {@link PreLaunchCaxton}, drawn to look like a Minecraft GUI: an inventory-style
 * grey panel with bevelled edges, a recessed slot for the icon, game-style buttons and a
 * segmented XP-bar style progress bar. The animations are stepped, like the game's: a spinner made
 * of squares, a bar of lit segments, and a check mark / cross that builds up pixel by pixel.
 * Must be created and used on the EDT; touches no Minecraft class.
 */
final class PreLaunchWindow {

    private enum State { DOWNLOADING, SUCCESS, FAILURE }

    private static final int WIN_W = 460;
    private static final int WIN_H = 236;

    private static final Color PANEL = new Color(0xC6C6C6);
    private static final Color BEVEL_LIGHT = new Color(0xFFFFFF);
    private static final Color BEVEL_DARK = new Color(0x555555);
    private static final Color FRAME = new Color(0x000000);
    private static final Color SLOT = new Color(0x2B2B2B);
    private static final Color INK = new Color(0x404040);
    private static final Color INK_SOFT = new Color(0x5E5E5E);
    private static final Color LIME = new Color(0x55FF55);
    private static final Color LIME_DARK = new Color(0x1F6B1F);
    private static final Color RED = new Color(0xFF5555);

    /** Pixel art as {column, row} cells, in the order they pop in. */
    private static final int[][] CHECK = {
            {0, 4}, {1, 5}, {2, 6}, {3, 5}, {4, 4}, {5, 3}, {6, 2}, {7, 1}, {8, 0},
            {0, 5}, {1, 6}, {2, 7}, {3, 6}, {4, 5}, {5, 4}, {6, 3}, {7, 2}, {8, 1}
    };
    private static final int[][] CROSS = {
            {0, 0}, {6, 0}, {1, 1}, {5, 1}, {2, 2}, {4, 2}, {3, 3}, {2, 4}, {4, 4}, {1, 5}, {5, 5}, {0, 6}, {6, 6},
            {1, 0}, {5, 0}, {0, 1}, {6, 1}, {5, 6}, {1, 6}, {0, 5}, {6, 5}
    };

    private final JDialog dialog = new JDialog();
    private final Panel panel = new Panel();
    private final Timer timer;
    private final boolean fades;
    private final long openedAt = System.nanoTime();

    private State state = State.DOWNLOADING;
    private long stateStart = openedAt;
    private String title;
    private String detail;
    private final List<GameButton> buttons = new ArrayList<>();
    private float opacity;
    private boolean closing;
    private Runnable afterClose;
    private long closeStart;

    private PreLaunchWindow(Map<String, String> text) {
        this.title = text.get("DL_TITLE");
        this.detail = text.get("DL_DETAIL");

        boolean canFade = false;
        try {
            GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            canFade = device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        } catch (Throwable ignored) {
        }

        dialog.setTitle(text.get("TITLE"));
        dialog.setUndecorated(true);
        dialog.setAlwaysOnTop(true);
        dialog.setResizable(false);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        if (canFade) {
            try {
                dialog.setOpacity(0.0F);
            } catch (Throwable t) {
                canFade = false;
            }
        }
        this.fades = canFade;
        this.opacity = canFade ? 0.0F : 1.0F;

        panel.setPreferredSize(new Dimension(WIN_W, WIN_H));
        panel.setLayout(null);
        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(null);

        MouseAdapter drag = new MouseAdapter() {
            private Point origin;

            @Override
            public void mousePressed(MouseEvent e) {
                origin = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (origin != null) {
                    Point p = dialog.getLocation();
                    dialog.setLocation(p.x + e.getX() - origin.x, p.y + e.getY() - origin.y);
                }
            }
        };
        panel.addMouseListener(drag);
        panel.addMouseMotionListener(drag);

        timer = new Timer(16, e -> tick());
        timer.start();
        dialog.setVisible(true);
    }

    static PreLaunchWindow open(Map<String, String> text) {
        return new PreLaunchWindow(text);
    }

    long openedAtNanos() {
        return openedAt;
    }

    /** Switches to the success state; {@code onChoice} receives {@code true} for "close the game". */
    void showSuccess(Map<String, String> text, Consumer<Boolean> onChoice) {
        enter(State.SUCCESS, text.get("DONE_TITLE"), text.get("DONE_DETAIL"));
        addButton(text.get("CLOSE"), () -> onChoice.accept(true));
        addButton(text.get("CONTINUE"), () -> onChoice.accept(false));
        layoutButtons();
    }

    void showFailure(Map<String, String> text, String error, Runnable onChoice) {
        enter(State.FAILURE, text.get("FAIL_TITLE"), String.format(text.get("FAIL_DETAIL"), error));
        addButton(text.get("OK"), onChoice);
        layoutButtons();
    }

    void close(Runnable after) {
        if (closing) {
            return;
        }
        closing = true;
        afterClose = after;
        closeStart = System.nanoTime();
    }

    private void enter(State next, String newTitle, String newDetail) {
        state = next;
        stateStart = System.nanoTime();
        title = newTitle;
        detail = newDetail;
    }

    private void addButton(String label, Runnable action) {
        GameButton button = new GameButton(label);
        button.addActionListener(e -> {
            for (GameButton b : buttons) {
                b.setEnabled(false);
            }
            action.run();
        });
        buttons.add(button);
        panel.add(button);
    }

    private void layoutButtons() {
        int gap = 8;
        int height = 24;
        int y = WIN_H - 22 - height;
        int right = WIN_W - 22;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            GameButton button = buttons.get(i);
            int width = Math.max(96, button.getPreferredSize().width + 8);
            right -= width;
            button.setBounds(right, y, width, height);
            right -= gap;
        }
        panel.repaint();
    }

    private void tick() {
        long now = System.nanoTime();
        if (closing) {
            float t = (now - closeStart) / 180_000_000F;
            opacity = Math.max(0.0F, 1.0F - t);
            applyOpacity();
            if (t >= 1.0F) {
                timer.stop();
                dialog.dispose();
                if (afterClose != null) {
                    afterClose.run();
                }
                return;
            }
        } else if (opacity < 1.0F) {
            opacity = Math.min(1.0F, (now - openedAt) / 200_000_000F);
            applyOpacity();
        }
        panel.repaint();
    }

    private void applyOpacity() {
        if (fades) {
            try {
                dialog.setOpacity(Math.max(0.0F, Math.min(1.0F, opacity)));
            } catch (Throwable ignored) {
            }
        }
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    private static Color mix(Color a, Color b, float t) {
        t = clamp(t);
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** Raised edge: light on the top/left, dark on the bottom/right. */
    private static void bevel(Graphics2D g, int x, int y, int w, int h, int size, Color light, Color dark) {
        g.setColor(light);
        g.fillRect(x, y, w, size);
        g.fillRect(x, y, size, h);
        g.setColor(dark);
        g.fillRect(x, y + h - size, w, size);
        g.fillRect(x + w - size, y, size, h);
    }

    private final class Panel extends JPanel {

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            long now = System.nanoTime();
            float seconds = (now - openedAt) / 1_000_000_000F;
            float sinceState = (now - stateStart) / 1_000_000_000F;

            g.setColor(FRAME);
            g.fillRect(0, 0, WIN_W, WIN_H);
            g.setColor(PANEL);
            g.fillRect(2, 2, WIN_W - 4, WIN_H - 4);
            bevel(g, 2, 2, WIN_W - 4, WIN_H - 4, 3, BEVEL_LIGHT, BEVEL_DARK);

            g.setFont(font(Font.BOLD, 14));
            g.setColor(INK);
            g.drawString("SmoothThai", 22, 31);

            int slotX = 22;
            int slotY = 52;
            int slotSize = 76;
            g.setColor(SLOT);
            g.fillRect(slotX, slotY, slotSize, slotSize);
            bevel(g, slotX, slotY, slotSize, slotSize, 2, BEVEL_DARK, BEVEL_LIGHT);

            int cx = slotX + slotSize / 2;
            int cy = slotY + slotSize / 2;
            if (state == State.DOWNLOADING) {
                drawSpinner(g, cx, cy, seconds);
            } else if (state == State.SUCCESS) {
                drawPixels(g, cx, cy, CHECK, LIME, sinceState);
            } else {
                drawPixels(g, cx, cy, CROSS, RED, sinceState);
            }

            drawText(g);
            drawBar(g, seconds, sinceState);
            g.dispose();
        }

        private void drawSpinner(Graphics2D g, int cx, int cy, float seconds) {
            int count = 8;
            int radius = 23;
            int size = 9;
            int head = (int) (seconds * 10) % count;
            for (int i = 0; i < count; i++) {
                double angle = i * (Math.PI * 2 / count) - Math.PI / 2;
                int back = (head - i + count) % count;
                Color c = mix(LIME, LIME_DARK, back / 5.0F);
                g.setColor(back > 5 ? new Color(0x3A3A3A) : c);
                int x = cx + (int) Math.round(Math.cos(angle) * radius) - size / 2;
                int y = cy + (int) Math.round(Math.sin(angle) * radius) - size / 2;
                g.fillRect(x, y, size, size);
            }
        }

        private void drawPixels(Graphics2D g, int cx, int cy, int[][] cells, Color color, float sinceState) {
            int cell = 6;
            int cols = 0;
            int rows = 0;
            for (int[] c : cells) {
                cols = Math.max(cols, c[0] + 1);
                rows = Math.max(rows, c[1] + 1);
            }
            int left = cx - cols * cell / 2;
            int top = cy - rows * cell / 2;
            int shown = (int) (sinceState / 0.045F);
            for (int i = 0; i < cells.length && i < shown; i++) {
                int x = left + cells[i][0] * cell;
                int y = top + cells[i][1] * cell;
                g.setColor(new Color(0, 0, 0, 120));
                g.fillRect(x + 2, y + 2, cell, cell);
                g.setColor(color);
                g.fillRect(x, y, cell, cell);
            }
        }

        private void drawText(Graphics2D g) {
            int x = 146;
            int maxWidth = WIN_W - x - 22;

            g.setFont(font(Font.BOLD, 17));
            g.setColor(INK);
            int y = 76;
            for (String line : wrap(title, g.getFontMetrics(), maxWidth)) {
                g.drawString(line, x, y);
                y += 22;
            }

            g.setFont(font(Font.PLAIN, 13));
            g.setColor(INK_SOFT);
            FontMetrics fm = g.getFontMetrics();
            y += 2;
            int lines = 0;
            for (String line : wrap(detail, fm, maxWidth)) {
                if (lines++ >= 3) {
                    break;
                }
                g.drawString(line, x, y);
                y += 17;
            }
        }

        private void drawBar(Graphics2D g, float seconds, float sinceState) {
            int x = 22;
            int y = 146;
            int w = WIN_W - 44;
            int h = 12;
            g.setColor(FRAME);
            g.fillRect(x, y, w, h);
            g.setColor(new Color(0x373737));
            g.fillRect(x + 2, y + 2, w - 4, h - 4);

            int block = 8;
            int gap = 2;
            int count = (w - 4 + gap) / (block + gap);
            if (state == State.DOWNLOADING) {
                int head = (int) (seconds * 22) % (count + 8);
                for (int i = 0; i < count; i++) {
                    int back = head - i;
                    if (back >= 0 && back < 8) {
                        g.setColor(mix(LIME, LIME_DARK, back / 8.0F));
                        g.fillRect(x + 2 + i * (block + gap), y + 2, block, h - 4);
                    }
                }
                return;
            }
            int lit = Math.min(count, (int) (sinceState / 0.6F * count));
            g.setColor(state == State.SUCCESS ? LIME : RED);
            for (int i = 0; i < lit; i++) {
                g.fillRect(x + 2 + i * (block + gap), y + 2, block, h - 4);
            }
        }
    }

    private static final class GameButton extends JButton {

        GameButton(String label) {
            super(label);
            setFont(font(Font.BOLD, 13));
            setForeground(Color.WHITE);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMargin(new java.awt.Insets(4, 16, 4, 16));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            boolean hover = getModel().isRollover() && isEnabled();
            boolean pressed = getModel().isPressed();
            int w = getWidth();
            int h = getHeight();

            g.setColor(hover ? Color.WHITE : FRAME);
            g.fillRect(0, 0, w, h);
            g.setColor(hover ? new Color(0x7A7AB0) : new Color(0x6F6F6F));
            g.fillRect(2, 2, w - 4, h - 4);
            if (pressed) {
                bevel(g, 2, 2, w - 4, h - 4, 2, new Color(0x3C3C3C), new Color(0xA0A0A0));
            } else {
                bevel(g, 2, 2, w - 4, h - 4, 2, new Color(0xA0A0A0), new Color(0x3C3C3C));
            }

            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(getFont());
            FontMetrics fm = g.getFontMetrics();
            int tx = (w - fm.stringWidth(getText())) / 2;
            int ty = (h - fm.getHeight()) / 2 + fm.getAscent() + (pressed ? 1 : 0);
            g.setColor(new Color(0x3F3F3F));
            g.drawString(getText(), tx + 1, ty + 1);
            g.setColor(isEnabled() ? Color.WHITE : new Color(0xA0A0A0));
            g.drawString(getText(), tx, ty);
            g.dispose();
        }
    }

    private static String family;

    /** A family that can draw both Latin and Thai; the logical Dialog font often cannot. */
    private static Font font(int style, int size) {
        if (family == null) {
            family = Font.DIALOG;
            String sample = "\u0e2a\u0e27\u0e31\u0e2a\u0e14\u0e35Caxton";
            for (String name : new String[]{"Leelawadee UI", "Tahoma", "Noto Sans Thai", "Noto Sans", "Segoe UI"}) {
                Font f = new Font(name, Font.PLAIN, 12);
                if (f.getFamily().equalsIgnoreCase(name) && f.canDisplayUpTo(sample) == -1) {
                    family = name;
                    break;
                }
            }
        }
        return new Font(family, style, size);
    }

    private static List<String> wrap(String text, FontMetrics fm, int maxWidth) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            int lastSpace = -1;
            for (int i = 0; i < paragraph.length(); i++) {
                char c = paragraph.charAt(i);
                line.append(c);
                if (c == ' ') {
                    lastSpace = line.length() - 1;
                }
                if (fm.stringWidth(line.toString()) > maxWidth && line.length() > 1) {
                    int cut = lastSpace > 0 ? lastSpace : line.length() - 1;
                    lines.add(line.substring(0, cut).trim());
                    String rest = line.substring(lastSpace > 0 ? lastSpace + 1 : line.length() - 1);
                    line = new StringBuilder(rest);
                    lastSpace = -1;
                }
            }
            lines.add(line.toString().trim());
        }
        return lines;
    }
}
