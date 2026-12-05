package view;

import interface_adapters.settings.SettingsController;
import interface_adapters.settings.SettingsViewModel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

public class SettingsView extends JPanel implements ActionListener {

    private SettingsController settingsController;

    private final JButton returnButton;

    public SettingsView(SettingsViewModel settingsViewModel) {
        this.settingsController = null;
        this.setLayout(null);

        JLabel statsTitle = new JLabel("STATS");
        ViewUtils.setFont(statsTitle, "Figtree Black", Font.PLAIN, 28, 0.08);
        ViewUtils.setRelativeBounds(statsTitle, 0.02, 0.02, 1, 0.1);
        statsTitle.setForeground(Color.white);

        JLabel settingsTitle = new JLabel("SETTINGS", SwingConstants.CENTER);
        ViewUtils.setFont(settingsTitle, "Figtree Black", Font.PLAIN, 28, 0.08);
        ViewUtils.setRelativeBounds(settingsTitle, 0.0, 0.02, 1, 0.1);
        settingsTitle.setForeground(Color.white);

        JPanel settingsPanel = new JPanel();
        ViewUtils.setRelativeBounds(settingsPanel, 0.65, 0, 0.35, 1);
        settingsPanel.setBackground(new Color(5, 5, 5));
        settingsPanel.add(settingsTitle);

        JPanel statsPanel = new JPanel();
        ViewUtils.setRelativeBounds(statsPanel, 0, 0, 0.65, 1);
        statsPanel.setBackground(new Color(5, 5, 10));


        JLabel statsSummary = new JLabel();
        ViewUtils.setFont(statsSummary, "Figtree SemiBold", Font.PLAIN, 16, 0.025);
        ViewUtils.setRelativeBounds(statsSummary, 0.05, 0.37, 0.55, 0.10);
        statsSummary.setForeground(new Color(171, 221, 255));
        settingsViewModel.addStatsListener(event -> statsSummary.setText((String) event.getNewValue()));

        returnButton = new JButton("<- Return");
        ViewUtils.setFont(returnButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(returnButton, 0.02, 0.88, 0.2, 0.1);
        returnButton.setFocusPainted(false);
        returnButton.setForeground(Color.white);
        returnButton.setBackground(new Color(196, 43, 64));
        returnButton.addActionListener(this);
        returnButton.setBorder(BorderFactory.createLineBorder(Color.white, 2));

        JLabel profilePicture = ViewUtils.createImage(SettingsViewModel.USER_PFP, 0.04, 0.15, 0.1);
        profilePicture.setBorder(BorderFactory.createLineBorder(Color.white, 6));

        JLabel username = new JLabel(settingsViewModel.getUserName());
        ViewUtils.setFont(username, "Figtree SemiBold", Font.PLAIN, 28, 0.06);
        ViewUtils.setRelativeBounds(username, 0.15, 0.18, 0.4, 0.1);
        username.setForeground(new Color(171, 221, 255));


        this.add(username);
        this.add(returnButton);

        this.add(statsSummary);
        this.add(profilePicture);
        this.add(statsTitle);
        this.add(settingsPanel);
        this.add(statsPanel);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent event) {
                settingsController.refreshStats();
            }
        });
    }

    public void setController(SettingsController settingsController) {
        this.settingsController = settingsController;
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        if (event.getSource().equals(returnButton)) {
            settingsController.switchToMainMenuView();
        }
    }
}
