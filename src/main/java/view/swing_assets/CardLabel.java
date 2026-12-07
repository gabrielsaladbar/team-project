package view.swing_assets;

import view.ViewUtils;

import javax.swing.*;
import java.awt.Rectangle;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CardLabel extends JLabel {
    private static final Map<Integer, Map<String, ImageIcon>> SCALED_CARDS = new ConcurrentHashMap<>();
    private String status;
    private String fillerFilePath;
    private String realFilePath;
    private String cardBackPath;
    public double x;
    public double y;
    public double width;

    public CardLabel(String realFilePath, String status, double xPct, double yPct, double widthPct,
                     String cardBackPath) {
        this.realFilePath = realFilePath;
        this.cardBackPath = cardBackPath;
        this.status = status;
        this.x = xPct;
        this.y = yPct;
        this.width = widthPct;

        updateStatus(status);
    }

    public void updateStatus(String newStatus) {
        this.status = newStatus;
        switch (status) {
            case "hidden":
                fillerFilePath = cardBackPath;
                break;
            case "folded":
                fillerFilePath = "/cards/folded_card.png";
                break;
            case "":
                fillerFilePath = "/cards/null_card.png";
                break;
            case "revealed":
                fillerFilePath = realFilePath;
                break;
        }
        int pixelWidth = (int) Math.round(width * ViewUtils.getScreenWidth());
        ImageIcon image = SCALED_CARDS.computeIfAbsent(pixelWidth, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(fillerFilePath, path -> ViewUtils.loadScaledImage(path, pixelWidth));
        Rectangle bounds = image == null ? new Rectangle() : new Rectangle(
                (int) (x * ViewUtils.getScreenWidth()), (int) (y * ViewUtils.getScreenHeight()),
                image.getIconWidth(), image.getIconHeight());
        if (getIcon() != image) {
            setIcon(image);
        }
        if (!getBounds().equals(bounds)) {
            setBounds(bounds);
        }
    }

    public void setRealFilePath(String realFilePath) {
        this.realFilePath = realFilePath;
    }

    public void setCardBackPath(String cardBackPath) {
        this.cardBackPath = cardBackPath;
        if ("hidden".equals(status)) {
            updateStatus(status);
        }
    }
}
