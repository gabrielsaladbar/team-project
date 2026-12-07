package view;

import interface_adapters.customized.CustomizeController;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.BorderFactory;
import java.awt.Color;
import java.awt.Font;

public final class CustomizeView extends JPanel {
    public CustomizeView(CustomizeController controller) {
        super(null);
        setBackground(new Color(5, 5, 5));

        JButton returnButton = new JButton("<- Return");
        ViewUtils.setFont(returnButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(returnButton, 0.02, 0.88, 0.2, 0.1);
        returnButton.setFocusPainted(false);
        returnButton.setForeground(Color.WHITE);
        returnButton.setBackground(new Color(196, 43, 64));
        returnButton.setBorder(BorderFactory.createLineBorder(Color.WHITE, 2));
        returnButton.addActionListener(event -> controller.returnToSettings());
        add(returnButton);
    }
}
