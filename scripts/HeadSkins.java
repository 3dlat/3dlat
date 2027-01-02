import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Draws the looks that are only a head: java scripts/HeadSkins.java [folder]. Each is a player skin of 512 pixels of which only
 * the head is used: every side of the head is 64 pixels wide, with a second layer 256 pixels to the right.
 */
public class HeadSkins {
    private static final int SIDE = 64;
    private static final int LAYER = 256;
    private static final Color INK = new Color(0x1B1B22);

    private BufferedImage image;

    public static void main(final String[] args) throws IOException {
        final File folder = new File(args.length > 0 ? args[0] : "src/main/resources/assets/kuudrasuite/textures/entity/heads");
        folder.mkdirs();
        for (final String name : new String[] {"owl", "toucan", "penguin", "flamingo", "parrot", "peacock", "stinky",
            "toast", "shivers", "old_tv"}) {
            final int faces = name.equals("stinky") || name.equals("toast") || name.equals("shivers") ? 1 : 3;
            for (int face = 0; face < faces; face++) {
                final HeadSkins head = new HeadSkins();
                head.image = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
                head.draw(name, face);
                ImageIO.write(head.image, "png", new File(folder, name + (face == 0 ? "" : "_" + face) + ".png"));
            }
        }
    }

    /** One side of the head; column 0 to 3 is right, front, left and back, and -1 the top, -2 the bottom. */
    private Graphics2D side(final int column, final boolean outer) {
        final int x = (column == -1 ? SIDE : column == -2 ? 2 * SIDE : column * SIDE) + (outer ? LAYER : 0);
        final Graphics2D g = image.createGraphics();
        g.clipRect(x, column < 0 ? 0 : SIDE, SIDE, SIDE);
        g.translate(x, column < 0 ? 0 : SIDE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    private void draw(final String name, final int face) {
        switch (name) {
            case "owl" -> owl();
            case "toucan" -> toucan();
            case "penguin" -> penguin();
            case "flamingo" -> flamingo();
            case "parrot" -> parrot();
            case "peacock" -> peacock();
            case "stinky" -> stinky();
            case "toast" -> toast();
            case "shivers" -> shivers();
            default -> tv(face);
        }
        if (face > 0 && !name.equals("old_tv")) {
            switch (name) {
                case "owl" -> rage(face, 13, 27, 11, 0x3C2759);
                case "toucan" -> rage(face, 17, 20, 7.5, 0xF7A21B);
                case "penguin" -> rage(face, 14, 26, 6.5, 0x12293F);
                case "flamingo" -> rage(face, 17, 23, 8, 0x8E2450);
                case "parrot" -> rage(face, 17, 24, 8, 0x12492D);
                default -> rage(face, 17, 25, 7, 0x0B2C55);
            }
        }
    }

    /** Lighter in the middle of each side, which makes the cube look rounder. */
    private void body(final int color, final int wing) {
        final Color base = new Color(color);
        for (int column = -2; column < 4; column++) {
            final Graphics2D g = side(column, false);
            g.setPaint(new RadialGradientPaint(32, 28, 48, new float[] {0, 1},
                    new Color[] {mix(base, Color.WHITE, 0.14), mix(base, Color.BLACK, 0.22)}));
            g.fillRect(0, 0, SIDE, SIDE);
        }
        for (final int column : new int[] {0, 2}) {
            final Graphics2D g = side(column, true);
            for (int i = 0; i < 3; i++) {
                g.setColor(mix(new Color(wing), Color.BLACK, 0.12 * i));
                oval(g, 32, 40 + i * 5, 17 - i * 3, 14 - i * 2);
            }
        }
        final Graphics2D tail = side(3, true);
        for (int i = -1; i <= 1; i++) {
            tail.setColor(mix(new Color(wing), Color.BLACK, i == 0 ? 0 : 0.18));
            shape(tail, 32 + i * 5, 34, 32 + i * 18 - 6, 62, 32 + i * 18 + 6, 62);
        }
    }

    private static Color mix(final Color a, final Color b, final double part) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * part),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * part),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * part));
    }

    private static void oval(final Graphics2D g, final double x, final double y, final double wide, final double high) {
        g.fill(new Ellipse2D.Double(x - wide, y - high, 2 * wide, 2 * high));
    }

    private static void shape(final Graphics2D g, final double... points) {
        final Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        g.fill(path);
    }

    /** Two round eyes at the same distance from the middle. */
    private static void eyes(final Graphics2D g, final double apart, final double y, final double size, final int iris) {
        for (final int way : new int[] {-1, 1}) {
            final double x = 32 + way * apart;
            g.setColor(Color.WHITE);
            oval(g, x, y, size, size);
            g.setColor(new Color(iris));
            oval(g, x, y, size * 0.78, size * 0.78);
            g.setColor(INK);
            oval(g, x, y, size * 0.5, size * 0.5);
            g.setColor(Color.WHITE);
            oval(g, x - size * 0.2, y - size * 0.25, size * 0.18, size * 0.18);
        }
    }

    private void owl() {
        body(0x7B5BA6, 0x5A3F83);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xE9DDF5));
        oval(g, 19, 27, 16, 17);
        oval(g, 45, 27, 16, 17);
        oval(g, 32, 60, 20, 16);
        g.setColor(new Color(0xB79AD6));
        for (int row = 0; row < 2; row++) {
            for (int i = -1; i <= 1; i++) {
                oval(g, 32 + i * 10 + row * 5 - 2.5, 52 + row * 7, 2.6, 2);
            }
        }
        eyes(g, 13, 27, 11, 0xF2B632);
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0xE58A2B));
        shape(front, 27, 33, 37, 33, 32, 44);
        front.setColor(new Color(0x5A3F83));
        shape(front, 2, 0, 20, 0, 6, 15);
        shape(front, 62, 0, 44, 0, 58, 15);
    }

    private void toucan() {
        body(0x2A2A35, 0x15151C);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xFFF3D6));
        oval(g, 32, 58, 24, 26);
        g.setColor(new Color(0x37B6D9));
        oval(g, 15, 20, 11, 11);
        oval(g, 49, 20, 11, 11);
        eyes(g, 17, 20, 7.5, 0x2F8F6B);
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0xF7A21B));
        oval(front, 32, 36, 13, 18);
        front.setColor(new Color(0xF9D648));
        oval(front, 32, 28, 10, 9);
        front.setColor(new Color(0xD9402F));
        oval(front, 32, 47, 8, 7);
        front.setColor(INK);
        shape(front, 27, 50, 37, 50, 32, 58);
        front.setStroke(new BasicStroke(1.4F));
        front.drawLine(20, 37, 44, 37);
    }

    private void penguin() {
        body(0x24507A, 0x173654);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xF6FAFF));
        oval(g, 20, 28, 16, 18);
        oval(g, 44, 28, 16, 18);
        oval(g, 32, 50, 26, 24);
        eyes(g, 14, 26, 6.5, 0x3B2A20);
        g.setColor(new Color(0xF7B3C2));
        oval(g, 10, 38, 5, 3.5);
        oval(g, 54, 38, 5, 3.5);
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0xF39A2D));
        shape(front, 24, 33, 40, 33, 32, 42);
        // A knitted scarf all the way round.
        for (int column = 0; column < 4; column++) {
            final Graphics2D scarf = side(column, true);
            for (int i = 0; i < 8; i++) {
                scarf.setColor(new Color(i % 2 == 0 ? 0x2FB8A0 : 0xF4F0E4));
                scarf.fillRect(i * 8, 52, 8, 8);
            }
        }
    }

    private void flamingo() {
        body(0xF58FB2, 0xE0628F);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xFCC9DA));
        oval(g, 32, 60, 24, 20);
        eyes(g, 17, 23, 8, 0x4AA3C7);
        g.setColor(new Color(0xE0628F));
        g.fillRect(8, 13, 18, 7);
        g.fillRect(38, 13, 18, 7);
        g.setColor(INK);
        g.setStroke(new BasicStroke(2F));
        for (final int way : new int[] {-1, 1}) {
            for (int i = 0; i < 3; i++) {
                g.drawLine(32 + way * (18 + i * 4), 20, 32 + way * (20 + i * 5), 15);
            }
        }
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0xFFF1DC));
        oval(front, 32, 35, 9, 10);
        front.setColor(INK);
        oval(front, 32, 44, 7, 7);
    }

    private void parrot() {
        body(0x2FA66A, 0x2C6FD1);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xF4C531));
        oval(g, 32, 62, 25, 20);
        g.setColor(new Color(0xF7F1E3));
        oval(g, 15, 25, 13, 12);
        oval(g, 49, 25, 13, 12);
        eyes(g, 17, 24, 8, 0xD9732B);
        final Graphics2D top = side(-1, false);
        top.setColor(new Color(0x2C6FD1));
        oval(top, 32, 40, 22, 26);
        g.setColor(new Color(0x2C6FD1));
        oval(g, 32, 0, 22, 9);
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0x4B4B57));
        oval(front, 32, 32, 9, 9);
        shape(front, 24, 34, 40, 34, 33, 51);
        front.setColor(new Color(0x6E6E7C));
        oval(front, 30, 29, 4, 3);
    }

    private void peacock() {
        body(0x1F6FC4, 0x1E9E8A);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0x1E9E8A));
        oval(g, 32, 62, 26, 18);
        g.setColor(Color.WHITE);
        oval(g, 15, 25, 12, 5);
        oval(g, 49, 25, 12, 5);
        eyes(g, 17, 25, 7, 0x6A3B1C);
        for (final int column : new int[] {0, 2, 3, -1}) {
            final Graphics2D feathers = side(column, false);
            for (int row = 0; row < 3; row++) {
                for (int i = 0; i < 4; i++) {
                    final double x = i * 18 + (row % 2) * 9 + 2;
                    final double y = 11 + row * 20;
                    feathers.setColor(new Color(0x2FBF86));
                    oval(feathers, x, y, 7.5, 9);
                    feathers.setColor(new Color(0xE3B23C));
                    oval(feathers, x, y + 1, 5, 6);
                    feathers.setColor(new Color(0x2B2F86));
                    oval(feathers, x, y + 2, 3, 3.6);
                }
            }
        }
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0xD9D3C4));
        shape(front, 26, 33, 38, 33, 32, 45);
        for (int i = -1; i <= 1; i++) {
            front.setColor(new Color(0x2FBF86));
            oval(front, 32 + i * 10, 5 + Math.abs(i) * 2, 4, 4);
            front.setColor(new Color(0xE3B23C));
            oval(front, 32 + i * 10, 5 + Math.abs(i) * 2, 2, 2);
        }
    }

    /** Sir Stinky, a block of blue cheese with a moustache and an eyeglass. */
    private void stinky() {
        final Random random = new Random(7);
        for (int column = -2; column < 4; column++) {
            final Graphics2D g = side(column, false);
            g.setPaint(new RadialGradientPaint(32, 28, 50, new float[] {0, 1},
                    new Color[] {new Color(0xF7F4EC), new Color(0xD5D3D0)}));
            g.fillRect(0, 0, SIDE, SIDE);
            for (int vein = 0; vein < 7; vein++) {
                double x = random.nextInt(SIDE);
                double y = random.nextInt(SIDE);
                for (int i = 0; i < 9; i++) {
                    g.setColor(new Color(i % 3 == 0 ? 0x3E5C8A : 0x7C97BD));
                    oval(g, x, y, 1.2 + random.nextDouble() * 1.8, 1 + random.nextDouble() * 1.4);
                    x += random.nextDouble() * 6 - 2;
                    y += random.nextDouble() * 5 - 1.5;
                }
            }
            // The rind.
            g.setColor(new Color(0x8A7F9E));
            g.fillRect(0, column < 0 ? 64 : 59, SIDE, 5);
        }
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xF7F4EC));
        oval(g, 32, 32, 26, 20);
        for (final int way : new int[] {-1, 1}) {
            // Sleepy eyes.
            g.setColor(INK);
            oval(g, 32 + way * 12, 25, 3.2, 4.4);
            g.setColor(new Color(0xCFC9DA));
            g.fillRect(32 + way * 12 - 6, 17, 12, 6);
        }
        g.setColor(new Color(0xB0587A));
        g.fillRect(29, 46, 6, 3);
        final Graphics2D front = side(1, true);
        front.setColor(new Color(0x4A3560));
        for (final int way : new int[] {-1, 1}) {
            oval(front, 32 + way * 6, 38, 7, 4.5);
            shape(front, 32 + way * 8, 34, 32 + way * 24, 28, 32 + way * 9, 43);
        }
        front.setColor(new Color(0xD9A441));
        front.setStroke(new BasicStroke(2F));
        front.draw(new Ellipse2D.Double(36, 17, 16, 16));
        front.drawLine(52, 27, 58, 58);
        // A small top hat, painted on.
        front.setColor(new Color(0x2C2338));
        front.fillRect(22, 0, 20, 8);
        front.fillRect(15, 8, 34, 4);
        front.setColor(new Color(0xB0587A));
        front.fillRect(22, 5, 20, 3);
    }

    /** Brows that slope down to the beak; furious birds also have red eyes, a throbbing vein and steam at the ears. */
    private void rage(final int level, final double apart, final double y, final double size, final int brow) {
        final Graphics2D g = side(1, true);
        for (final int way : new int[] {-1, 1}) {
            final double outer = 32 + way * (apart + size + 2);
            final double inner = 32 + way * (apart - size - 1);
            if (level == 2) {
                g.setColor(new Color(0xD8321F));
                oval(g, 32 + way * apart, y, size * 0.8, size * 0.8);
                g.setColor(INK);
                oval(g, 32 + way * apart, y + 1, size * 0.4, size * 0.4);
            }
            g.setColor(new Color(brow));
            final double drop = level == 2 ? size * 0.35 : 0;
            shape(g, outer, y - size - 5, outer, y - size + 1, inner, y - 1 + drop, inner, y - 7 + drop);
        }
        if (level == 2) {
            g.setColor(new Color(0xD8321F));
            g.setStroke(new BasicStroke(1.8F));
            g.drawLine(48, 3, 51, 6);
            g.drawLine(57, 3, 54, 6);
            g.drawLine(48, 12, 51, 9);
            g.drawLine(57, 12, 54, 9);
            for (final int column : new int[] {0, 2}) {
                final Graphics2D steam = side(column, true);
                steam.setColor(new Color(0xF2F2F2));
                oval(steam, 32, 16, 6, 5);
                oval(steam, 24, 11, 7, 6);
                oval(steam, 39, 9, 8, 6);
            }
        }
    }

    /** A slice with a dark crust, melting butter on its head and no patience. */
    private void toast() {
        for (int column = -2; column < 4; column++) {
            final Graphics2D g = side(column, false);
            g.setColor(new Color(0x9A5A2A));
            g.fillRect(0, 0, SIDE, SIDE);
            if (column == 1 || column == 3) {
                g.setPaint(new RadialGradientPaint(32, 32, 44, new float[] {0, 1},
                        new Color[] {new Color(0xF3D09A), new Color(0xD59A55)}));
                g.fillRoundRect(5, 5, 54, 54, 16, 16);
            }
        }
        final Random random = new Random(3);
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0xC98B47));
        for (int i = 0; i < 26; i++) {
            oval(g, 9 + random.nextInt(46), 9 + random.nextInt(46), 1, 0.8);
        }
        for (final int way : new int[] {-1, 1}) {
            g.setColor(INK);
            oval(g, 32 + way * 11, 30, 3.4, 4);
            g.setColor(new Color(0x6B3A18));
            shape(g, 32 + way * 19, 18, 32 + way * 19, 22, 32 + way * 5, 28, 32 + way * 5, 23);
            oval(g, 32 + way * 11, 36, 4, 1);
        }
        g.setColor(INK);
        g.setStroke(new BasicStroke(2.4F));
        g.drawArc(23, 43, 18, 12, 20, 140);
        final Color butter = new Color(0xFFE66D);
        final Graphics2D top = side(-1, true);
        top.setColor(butter);
        top.fillRoundRect(16, 22, 32, 42, 6, 6);
        final Graphics2D drip = side(1, true);
        drip.setColor(butter);
        drip.fillRect(16, 0, 32, 5);
        drip.fillRoundRect(19, 0, 6, 13, 6, 6);
        drip.fillRoundRect(38, 0, 7, 10, 7, 7);
    }

    /** A freezing ice cube with ear muffs. */
    private void shivers() {
        for (int column = -2; column < 4; column++) {
            final Graphics2D g = side(column, false);
            g.setPaint(new RadialGradientPaint(24, 22, 56, new float[] {0, 1},
                    new Color[] {new Color(0xDDF6FF), new Color(0x6FBDE6)}));
            g.fillRect(0, 0, SIDE, SIDE);
            g.setColor(new Color(0xB8E6FA));
            g.setStroke(new BasicStroke(3F));
            g.drawRect(2, 2, 59, 59);
            g.setColor(new Color(0xF4FCFF));
            shape(g, 6, 20, 20, 6, 27, 6, 6, 27);
            shape(g, 6, 32, 32, 6, 35, 6, 6, 35);
        }
        final Graphics2D g = side(1, false);
        for (final int way : new int[] {-1, 1}) {
            g.setColor(new Color(0x1F4E73));
            oval(g, 32 + way * 12, 30, 4, 5);
            g.setColor(Color.WHITE);
            oval(g, 32 + way * 12 - 1.2, 28, 1.3, 1.5);
            g.setColor(new Color(0x2F6E99));
            shape(g, 32 + way * 19, 23, 32 + way * 19, 20, 32 + way * 6, 16, 32 + way * 6, 19);
            g.setColor(new Color(0xF3A6C0));
            oval(g, 32 + way * 20, 39, 4, 2.5);
        }
        // Chattering teeth.
        g.setColor(new Color(0x1F4E73));
        g.fillRoundRect(20, 42, 24, 11, 5, 5);
        for (int i = 0; i < 5; i++) {
            g.setColor(Color.WHITE);
            g.fillRect(22 + i * 4, 44 - i % 2, 3, 3);
            g.fillRect(22 + i * 4, 48 + i % 2, 3, 3);
        }
        for (final int column : new int[] {0, 2}) {
            final Graphics2D muff = side(column, true);
            muff.setColor(new Color(0xE2557B));
            oval(muff, 32, 30, 15, 15);
            muff.setColor(new Color(0xF49AB3));
            oval(muff, 32, 30, 10, 10);
        }
        final Graphics2D band = side(-1, true);
        band.setColor(new Color(0x8F3350));
        band.fillRect(0, 28, SIDE, 8);
    }

    /** A wooden television whose programme is a face: happy, asleep or only noise. */
    private void tv(final int face) {
        for (int column = -2; column < 4; column++) {
            final Graphics2D g = side(column, false);
            g.setColor(new Color(0x7A4B2C));
            g.fillRect(0, 0, SIDE, SIDE);
            g.setColor(new Color(0x65391F));
            for (int y = 5; y < SIDE; y += 9) {
                g.fillRect(0, y, SIDE, 2);
            }
        }
        final Graphics2D back = side(3, false);
        back.setColor(new Color(0x2A1A10));
        for (int y = 16; y < 48; y += 7) {
            back.fillRoundRect(14, y, 36, 3, 3, 3);
        }
        final Graphics2D g = side(1, false);
        g.setColor(new Color(0x2B2B30));
        g.fillRoundRect(4, 5, 56, 42, 12, 12);
        g.setColor(new Color(face == 0 ? 0x2F9E8F : face == 1 ? 0x27305E : 0x55555C));
        g.fillRoundRect(7, 8, 50, 36, 10, 10);
        if (face == 2) {
            final Random random = new Random(11);
            for (int i = 0; i < 420; i++) {
                final int gray = random.nextInt(256);
                g.setColor(new Color(gray, gray, gray));
                g.fillRect(9 + random.nextInt(45), 10 + random.nextInt(31), 2, 2);
            }
        }
        g.setColor(face == 2 ? Color.BLACK : new Color(0xEFFFF6));
        g.setStroke(new BasicStroke(3F));
        for (final int way : new int[] {-1, 1}) {
            final int x = 32 + way * 11;
            if (face == 0) {
                oval(g, x, 21, 3.5, 5);
            } else if (face == 1) {
                g.drawLine(x - 4, 23, x + 4, 23);
            } else {
                g.drawLine(x - 4, 17, x + 4, 25);
                g.drawLine(x + 4, 17, x - 4, 25);
            }
        }
        if (face == 0) {
            g.drawArc(21, 22, 22, 15, 200, 140);
        } else if (face == 1) {
            g.drawOval(29, 31, 6, 7);
            g.setStroke(new BasicStroke(1.6F));
            g.drawPolyline(new int[] {47, 53, 47, 53}, new int[] {11, 11, 17, 17}, 4);
        } else {
            g.drawPolyline(new int[] {21, 26, 31, 36, 41}, new int[] {36, 32, 36, 32, 36}, 5);
        }
        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(i == 0 ? 0xD9A441 : 0xCFC6B8));
            oval(g, 40 + i * 8, 55, 3, 3);
        }
        g.setColor(new Color(0x2A1A10));
        for (int i = 0; i < 4; i++) {
            g.fillRect(8 + i * 6, 51, 3, 8);
        }
    }
}
