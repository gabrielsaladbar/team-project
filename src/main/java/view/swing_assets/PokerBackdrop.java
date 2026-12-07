package view.swing_assets;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Random;

/** Draws a low-resolution animated texture that blends two colors. */
public final class PokerBackdrop {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 180;
    private static final int FRAME_DELAY_MS = 33;
    private static final long CYCLE_NANOS = 15_000_000_000L;

    private final BufferedImage frame = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
    private final int[] pixels = ((DataBufferInt) frame.getRaster().getDataBuffer()).getData();
    private final float[] spiral = new float[pixels.length];
    private final float[] ripple = new float[pixels.length];
    private final float[] light = new float[pixels.length];
    private final byte[] grain = new byte[pixels.length];
    private final long startTime = System.nanoTime();
    private final Color firstColor;
    private final Color secondColor;

    public PokerBackdrop(JComponent owner, Color firstColor, Color secondColor) {
        this.firstColor = firstColor;
        this.secondColor = secondColor;
        Random noise = new Random(207);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int index = y * WIDTH + x;
                double dx = (x + 0.5) / WIDTH * 2 - 1;
                double dy = (y + 0.5) / HEIGHT * 2 - 1;
                double radius = Math.hypot(dx, dy);
                spiral[index] = (float) (3 * Math.atan2(dy, dx) + 10 * radius);
                ripple[index] = (float) (18 * radius + 3 * dx - 2 * dy);
                light[index] = (float) (0.38 + 0.62 * Math.min(1, radius));
                grain[index] = (byte) (noise.nextInt(3) - 1);
            }
        }

        Timer timer = new Timer(FRAME_DELAY_MS, event -> owner.repaint());
        owner.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (owner.isShowing()) {
                    timer.start();
                } else {
                    timer.stop();
                }
            }
        });
    }

    public void paint(Graphics graphics, int width, int height) {
        long elapsed = System.nanoTime() - startTime;
        double time = (elapsed % CYCLE_NANOS) / (double) CYCLE_NANOS * 2 * Math.PI;
        for (int i = 0; i < pixels.length; i++) {
            double wave = Math.sin(spiral[i] - time + 1.25 * Math.sin(ripple[i] + 2 * time));
            double blend = (wave + 1) / 2;
            int shade = (int) Math.round(light[i] * (wave < 0 ? 3 * wave : 6 * wave))
                    + grain[i];
            int red = blendChannel(firstColor.getRed(), secondColor.getRed(), blend, shade);
            int green = blendChannel(firstColor.getGreen(), secondColor.getGreen(), blend, shade);
            int blue = blendChannel(firstColor.getBlue(), secondColor.getBlue(), blend, shade);
            pixels[i] = (red << 16) | (green << 8) | blue;
        }

        Graphics2D canvas = (Graphics2D) graphics.create();
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        canvas.drawImage(frame, 0, 0, width, height, null);
        canvas.dispose();
    }

    private static int blendChannel(int first, int second, double blend, int shade) {
        int channel = first + (int) Math.round((second - first) * blend) + shade;
        return Math.max(0, Math.min(255, channel));
    }
}
