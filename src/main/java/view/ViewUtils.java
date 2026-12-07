package view;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public final class ViewUtils {

    private static final int screenWidth;
    private static final int screenHeight;
    private static final Map<String, Font> fonts = new HashMap<>();

    // runs when class is first loaded
    static {
        Dimension screenSize = GraphicsEnvironment.isHeadless()
                ? new Dimension(1280, 720) : Toolkit.getDefaultToolkit().getScreenSize();
        screenWidth = screenSize.width;
        screenHeight = screenSize.height;

        loadFigtreeFont("Black");
        loadFigtreeFont("Medium");
        loadFigtreeFont("SemiBold");
        loadFigtreeFont("ExtraBold");
    }

    private ViewUtils() {}

    public static int getScreenWidth() { return screenWidth; }

    public static int getScreenHeight() {
        return screenHeight;
    }

    public static void setRelativeBounds(Component comp, double xPct, double yPct,
                                         double widthPct, double heightPct) {
        int x = (int) (getScreenWidth() * xPct);
        int y = (int) (getScreenHeight() * yPct);
        int width = (int) (getScreenWidth() * widthPct);
        int height = (int) (getScreenHeight() * heightPct);
        comp.setBounds(x, y, width, height);
    }

    public static void setFont(Component comp, String font, int style, int minSize, double relativeSize) {
        int relSize = (int) (screenHeight * relativeSize);
        int size = Math.max(minSize, relSize);
        Font bundledFont = fonts.get(font);
        comp.setFont(bundledFont == null
                ? new Font(font, style, size)
                : bundledFont.deriveFont(style, (float) size));
    }

    private static void loadFigtreeFont(String weight) {
        String filePath = "/Figtree Font/Figtree-" + weight + ".ttf";
        try (InputStream is = ViewUtils.class.getResourceAsStream(filePath);) {
            if (is == null) {
                return;
            }
            fonts.put("Figtree " + weight, Font.createFont(Font.TRUETYPE_FONT, is));
        } catch (FontFormatException | IOException e) {
            e.printStackTrace();
        }
    }

    private static ImageIcon loadImage(String filePath) {
        URL url = ViewUtils.class.getResource(filePath);
        if (url == null) {
            return null;
        }
        return new ImageIcon(url);
    }

    public static ImageIcon profileIcon(String reference, String fallback, int size) {
        File file = new File(reference);
        ImageIcon photo = file.isFile() ? new ImageIcon(file.getPath())
                : reference.startsWith("/") ? loadImage(reference) : null;
        if (photo == null || photo.getIconWidth() <= 0 || photo.getIconHeight() <= 0) {
            photo = loadImage(fallback);
        }
        if (photo == null) {
            return null;
        }
        double scale = (double) size / Math.max(photo.getIconWidth(), photo.getIconHeight());
        int width = Math.max(1, (int) (photo.getIconWidth() * scale));
        int height = Math.max(1, (int) (photo.getIconHeight() * scale));
        return new ImageIcon(photo.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH));
    }

    public static JLabel createImage(String filePath, double xPct, double yPct, double widthPct) {
        int width = (int) Math.round(widthPct * getScreenWidth());
        ImageIcon image = loadScaledImage(filePath, width);
        JLabel label = new JLabel(image);
        if (image != null) {
            setRelativeLocation(label, xPct, yPct);
            label.setSize(image.getIconWidth(), image.getIconHeight());
        }
        return label;
    }

    public static ImageIcon loadScaledImage(String filePath, int width) {
        ImageIcon image = loadImage(filePath);
        if (image == null || image.getIconWidth() <= 0) {
            return null;
        }

        int height = (int) Math.round(width * ((double) image.getIconHeight() / image.getIconWidth()));
        return new ImageIcon(image.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH));
    }

    public static void setRelativeSquareBounds(Component comp, double xPct, double yPct, double sizePct) {
        int x = (int) (getScreenWidth() * xPct);
        int y = (int) (getScreenHeight() * yPct);
        int size = (int) (getScreenHeight() * sizePct);
        comp.setBounds(x, y, size, size);
    }

    public static JButton createImageButton(String filePath, double xPct, double yPct, double widthPct) {
        ImageIcon image = loadImage(filePath);
        if (image == null || image.getIconWidth() <= 0) {
            return new JButton();
        }

        int x = (int) (xPct * getScreenWidth());
        int y = (int) (yPct * getScreenHeight());
        int width = (int) Math.round(widthPct * getScreenWidth());
        int height = (int) Math.round(width * ((double) image.getIconHeight() / image.getIconWidth()));

        Image scaledImage = image.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH);

        JButton button = new JButton();
        button.setIcon(new ImageIcon(scaledImage));
        button.setBounds(x, y, width, height);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setOpaque(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        return button;
    }

    public static void setRelativeLocation(Component comp, double xPct, double yPct) {
        int x = (int) (xPct * getScreenWidth());
        int y = (int) (yPct * getScreenHeight());
        comp.setLocation(x, y);
    }
}
