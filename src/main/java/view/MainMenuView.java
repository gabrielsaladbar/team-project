package view;

import interface_adapters.main_menu.MainMenuController;
import interface_adapters.main_menu.MainMenuViewModel;
import view.swing_assets.PokerBackdrop;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class MainMenuView extends JPanel implements ActionListener {

    private final String viewName = "Main Menu";
    private final MainMenuViewModel viewModel;
    private MainMenuController mainMenuController = null;

    public final JLabel titleLabel;
    public final JButton playButton;
    public final JButton settingsButton;
    public final JButton exitButton;
    private final JLabel createProfileHint;
    private final PokerBackdrop backdrop = new PokerBackdrop(this, new Color(5, 5, 5), new Color(5, 5, 5));


    public MainMenuView(MainMenuViewModel mainMenuViewModel) {
        this.viewModel = mainMenuViewModel;
        this.setLayout(null);

        //Game title setup
        titleLabel = new JLabel(MainMenuViewModel.TITLE_LABEL, SwingConstants.CENTER);
        titleLabel.setForeground(Color.white);
        ViewUtils.setFont(titleLabel, "Figtree SemiBold", Font.BOLD, 28, 0.06);
        ViewUtils.setRelativeBounds(titleLabel, 0.0, 0.3, 1.0, 0.15);

        //Play Button set up
        playButton = new JButton(MainMenuViewModel.PLAY_LABEL);
        ViewUtils.setFont(playButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(playButton, 0.255, 0.5, 0.15, 0.1);
        playButton.setBackground(new Color(9, 150, 14));
        playButton.setForeground(Color.white);
        playButton.setFocusPainted(false);
        playButton.addActionListener(this);
        playButton.setBorder(BorderFactory.createLineBorder(Color.white, 2));

        settingsButton = new JButton(MainMenuViewModel.SETTINGS_LABEL);
        ViewUtils.setFont(settingsButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(settingsButton, 0.425, 0.5, 0.15, 0.1);
        settingsButton.setBackground(new Color(73, 109, 140));
        settingsButton.setForeground(Color.white);
        settingsButton.setFocusPainted(false);
        settingsButton.addActionListener(this);
        settingsButton.setBorder(BorderFactory.createLineBorder(Color.white, 2));

        createProfileHint = new JLabel(
                "<html><div align='center'>&uarr;<br>Create a profile to start playing</div></html>",
                SwingConstants.CENTER);
        createProfileHint.setForeground(new Color(171, 221, 255));
        ViewUtils.setFont(createProfileHint, "Figtree SemiBold", Font.PLAIN, 14, 0.021);
        ViewUtils.setRelativeBounds(createProfileHint, 0.35, 0.61, 0.30, 0.10);
        createProfileHint.setVisible(false);

        exitButton = new JButton(MainMenuViewModel.EXIT_LABEL);
        ViewUtils.setRelativeBounds(exitButton, 0.595, 0.5, 0.15, 0.1);
        ViewUtils.setFont(exitButton, "Figtree Black", Font.BOLD, 28, 0.04);
        exitButton.setBackground(new Color(196, 43, 64));
        exitButton.setForeground(Color.white);
        exitButton.setFocusPainted(false);
        exitButton.addActionListener(this);
        exitButton.setBorder(BorderFactory.createLineBorder(Color.white, 2));

        //colors
        this.setBackground(new Color(5,5,5));

        this.add(playButton);
        this.add(titleLabel);
        this.add(settingsButton);
        this.add(exitButton);
        this.add(createProfileHint);

    }

    public void setSavedProfilesAvailable(boolean available) {
        playButton.setEnabled(available);
        playButton.setBackground(available ? new Color(9, 150, 14) : new Color(48, 48, 52));
        playButton.setBorder(BorderFactory.createLineBorder(
                available ? Color.WHITE : new Color(96, 96, 102), 2));
        createProfileHint.setVisible(!available);
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        if (event.getSource().equals(playButton)) {
            mainMenuController.switchToLobbyView();
        }
        if (event.getSource().equals(settingsButton)) {
            mainMenuController.switchToSettingsView();
        }
        if (event.getSource().equals(exitButton)) {
            mainMenuController.exitApplication();
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        backdrop.paint(graphics, getWidth(), getHeight());
    }

    public void setController(MainMenuController mainMenuController) {
        this.mainMenuController = mainMenuController;
    }
}
