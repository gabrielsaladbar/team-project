package view;

import interface_adapters.customized.CustomizeController;
import interface_adapters.customized.CustomizeViewModel;
import interface_adapters.customized.CustomizeViewModel.CardBack;
import interface_adapters.customized.CustomizeViewModel.Table;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

public final class CustomizeView extends JPanel {
    private static final Color TILE = new Color(15, 15, 21);
    private static final Color SELECTED_TILE = new Color(45, 45, 45);
    private static final Color BORDER = new Color(62, 70, 86);
    private final CustomizeViewModel model;

    public CustomizeView(CustomizeController controller, CustomizeViewModel model) {
        super(null);
        this.model = model;
        setBackground(new Color(5, 5, 5));

        JLabel heading = new JLabel("Customize your game");
        heading.setForeground(Color.WHITE);
        ViewUtils.setFont(heading, "Figtree Black", Font.BOLD, 26, 0.045);
        ViewUtils.setRelativeBounds(heading, 0.08, 0.02, 0.84, 0.08);
        add(heading);

        JPanel tables = new JPanel();
        ViewUtils.setRelativeBounds(tables, 0.08, 0.12, 0.84, 0.34);
        Map<Table, JToggleButton> tableOptions = addOptions(tables, "Tables", Table.values(),
                Table::resourcePath, Table::requirement, model::isUnlocked, controller::selectTable);
        tableOptions.get(model.getTable()).setSelected(true);
        model.addTableListener(event -> tableOptions.get(model.getTable()).setSelected(true));
        model.addUnlockListener(event -> tableOptions.get(model.getTable()).setSelected(true));
        add(tables);

        JPanel cards = new JPanel();
        ViewUtils.setRelativeBounds(cards, 0.08, 0.48, 0.84, 0.34);
        Map<CardBack, JToggleButton> cardOptions = addOptions(cards, "Card backs", CardBack.values(),
                CardBack::resourcePath, CardBack::requirement, model::isUnlocked, controller::selectCardBack);
        cardOptions.get(model.getCardBack()).setSelected(true);
        model.addCardBackListener(event -> cardOptions.get(model.getCardBack()).setSelected(true));
        model.addUnlockListener(event -> cardOptions.get(model.getCardBack()).setSelected(true));
        add(cards);

        JButton returnButton = new JButton("<- Return");
        ViewUtils.setFont(returnButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(returnButton, 0.02, 0.88, 0.2, 0.1);
        returnButton.setFocusPainted(false);
        returnButton.setForeground(Color.WHITE);
        returnButton.setBackground(new Color(196, 43, 64));
        returnButton.setBorder(BorderFactory.createLineBorder(Color.WHITE, 2));
        returnButton.addActionListener(event -> controller.returnToSettings());
        add(returnButton);

        JLabel message = new JLabel();
        message.setForeground(new Color(255, 181, 181));
        ViewUtils.setFont(message, "Figtree SemiBold", Font.PLAIN, 14, 0.021);
        ViewUtils.setRelativeBounds(message, 0.24, 0.88, 0.68, 0.1);
        model.addMessageListener(event -> message.setText((String) event.getNewValue()));
        add(message);
    }

    private <T extends Enum<T>> Map<T, JToggleButton> addOptions(
            JPanel section, String heading, T[] choices, Function<T, String> resourcePath,
            Function<T, String> requirement, Predicate<T> unlocked, Consumer<T> select) {
        section.setLayout(new BorderLayout(0, 10));
        section.setBackground(new Color(24, 24, 28));
        section.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(12, 16, 12, 16)));

        JLabel title = new JLabel(heading);
        title.setForeground(Color.WHITE);
        ViewUtils.setFont(title, "Figtree Black", Font.BOLD, 20, 0.035);
        section.add(title, BorderLayout.NORTH);

        JPanel tiles = new JPanel(new GridLayout(1, choices.length, 10, 0));
        tiles.setOpaque(false);
        section.add(tiles, BorderLayout.CENTER);
        int previewWidth = (section.getWidth() - 34 - 10 * (choices.length - 1)) / choices.length - 36;
        JLabel hintSize = requirementLabel();
        int previewHeight = section.getHeight() - title.getPreferredSize().height
                - hintSize.getPreferredSize().height - 92;
        ButtonGroup group = new ButtonGroup();
        Map<T, JToggleButton> buttons = new EnumMap<>(choices[0].getDeclaringClass());
        for (T choice : choices) {
            String color = choice.name().substring(0, 1) + choice.name().substring(1).toLowerCase(Locale.ROOT);
            ImageIcon preview = previewIcon(resourcePath.apply(choice), previewWidth, previewHeight);
            JToggleButton tile = new JToggleButton(color, preview);
            ImageIcon locked = lockedPreview(preview);
            tile.setContentAreaFilled(false);
            tile.setFocusPainted(false);
            tile.setOpaque(true);
            tile.getAccessibleContext().setAccessibleName(heading + " — " + color);
            tile.setVerticalTextPosition(SwingConstants.BOTTOM);
            tile.setHorizontalTextPosition(SwingConstants.CENTER);
            tile.setIconTextGap(6);
            tile.setForeground(Color.WHITE);
            ViewUtils.setFont(tile, "Figtree SemiBold", Font.BOLD, 13, 0.021);
            tile.addItemListener(event -> updateTile(tile));
            tile.addActionListener(event -> select.accept(choice));
            updateTile(tile);
            group.add(tile);
            JLabel hint = requirementLabel();
            JPanel option = new JPanel(new BorderLayout(0, 3));
            option.setOpaque(false);
            option.add(tile, BorderLayout.CENTER);
            option.add(hint, BorderLayout.SOUTH);
            Runnable updateLock = () -> {
                boolean available = unlocked.test(choice);
                tile.setEnabled(available && model.hasProfile());
                tile.setDisabledIcon(available ? preview : locked);
                String text = available ? " " : requirement.apply(choice);
                hint.setText(text);
                tile.setToolTipText(available ? null : text);
                tile.getAccessibleContext().setAccessibleDescription(available ? null : text);
            };
            updateLock.run();
            model.addUnlockListener(event -> updateLock.run());
            tiles.add(option);
            buttons.put(choice, tile);
        }
        return buttons;
    }

    private static JLabel requirementLabel() {
        JLabel label = new JLabel(" ", SwingConstants.CENTER);
        label.setForeground(new Color(205, 205, 211));
        ViewUtils.setFont(label, "Figtree SemiBold", Font.PLAIN, 11, 0.017);
        return label;
    }

    private static ImageIcon lockedPreview(ImageIcon preview) {
        int width = preview.getIconWidth();
        int height = preview.getIconHeight();
        int lockSize = Math.min(128, Math.max(1, Math.min(width, height) - 4));
        ImageIcon lock = previewIcon("/lock.png", lockSize, lockSize);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        preview.paintIcon(null, graphics, 0, 0);
        graphics.setColor(new Color(75, 75, 75, 145));
        graphics.fillRect(0, 0, width, height);
        lock.paintIcon(null, graphics, (width - lock.getIconWidth()) / 2, (height - lock.getIconHeight()) / 2);
        graphics.dispose();
        return new ImageIcon(image);
    }

    private static void updateTile(JToggleButton tile) {
        boolean selected = tile.isSelected();
        tile.setBackground(selected ? SELECTED_TILE : TILE);
        tile.setBorder(BorderFactory.createLineBorder(selected ? Color.WHITE : BORDER, 2));
    }

    private static ImageIcon previewIcon(String path, int maxWidth, int maxHeight) {
        ImageIcon image = new ImageIcon(CustomizeView.class.getResource(path));
        double scale = Math.min((double) maxWidth / image.getIconWidth(), (double) maxHeight / image.getIconHeight());
        int width = Math.max(1, (int) (image.getIconWidth() * scale));
        int height = Math.max(1, (int) (image.getIconHeight() * scale));
        return new ImageIcon(image.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH));
    }
}
