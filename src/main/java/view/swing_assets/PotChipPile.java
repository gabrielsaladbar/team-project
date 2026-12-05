package view.swing_assets;

import javax.swing.ImageIcon;
import javax.swing.JComponent;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** A compact visual representation of the money in the pot. */
public final class PotChipPile extends JComponent {
    private static final String[] COLORS = {"white", "red", "green", "blue", "black"};
    private static final double[] CHIP_X = {0.44, 0.54, 0.35, 0.62, 0.26, 0.70, 0.17, 0.79, 0.09, 0.86};
    private static final double[] CHIP_Y = {0.67, 0.76, 0.80, 0.59, 0.66, 0.77, 0.84, 0.64, 0.74, 0.81};
    private static final int MAX_STACK_HEIGHT = 30;
    private static final int MAX_CHIPS = CHIP_X.length * MAX_STACK_HEIGHT;

    private final Image[][] sprites = new Image[COLORS.length][2];
    private final List<Integer> chips = new ArrayList<>();
    private int pot;

    public PotChipPile() {
        for (int color = 0; color < COLORS.length; color++) {
            for (int variant = 0; variant < sprites[color].length; variant++) {
                String path = "/chips/" + COLORS[color] + "_chip" + (variant + 1) + ".png";
                URL resource = getClass().getResource(path);
                if (resource != null) {
                    sprites[color][variant] = new ImageIcon(resource).getImage();
                }
            }
        }
    }

    public void updatePot(int amount, List<Integer> chipValues) {
        if (amount < pot) {
            chips.clear();
            pot = 0;
        }

        if (amount > pot && chipValues.size() == COLORS.length && chipValues.get(0) > 0) {
            addChips(amount - pot, chipValues);
        }
        pot = amount;
        repaint();
    }

    private void addChips(int added, List<Integer> values) {
        int smallest = values.get(0);
        while (added >= smallest && chips.size() < MAX_CHIPS) {
            int color = values.size() - 1;
            while (color > 0 && (values.get(color) > added || values.get(color) <= 0)) {
                color--;
            }
            chips.add(color);
            added -= values.get(color);
        }
        if (added > 0 && chips.size() < MAX_CHIPS) {
            chips.add(0);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D canvas = (Graphics2D) graphics.create();
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int width = Math.max(1, (int) (getWidth() * 0.16));
        int baseHeight = (int) (getHeight() * 0.28);
        for (int i = 0; i < chips.size(); i++) {
            int slot = i % CHIP_X.length;
            int layer = i / CHIP_X.length;
            Image chip = sprites[chips.get(i)][(slot + layer) % 2];
            if (chip != null) {
                int height = Math.max(1, width * chip.getHeight(null) / chip.getWidth(null));
                int x = (int) (getWidth() * CHIP_X[slot]) - width / 2;
                int y = getHeight() - (int) (baseHeight * (1 - CHIP_Y[slot]))
                        - layer * height / 2 - height;
                canvas.drawImage(chip, x, y, width, height, null);
            }
        }
        canvas.dispose();
    }
}
