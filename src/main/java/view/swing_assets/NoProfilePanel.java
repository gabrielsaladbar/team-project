package view.swing_assets;

import view.ViewUtils;

import javax.swing.*;
import java.awt.*;

/** Centered message for the Stats area while no profile is selected. */
public final class NoProfilePanel extends JPanel {
    private final JLabel title = new JLabel("", SwingConstants.CENTER);
    private final JLabel hint = new JLabel("", SwingConstants.CENTER);

    public NoProfilePanel(boolean profilesAvailable) {
        super(new BorderLayout(0, 8));
        setBackground(new Color(24, 24, 28));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 70, 86)),
                BorderFactory.createEmptyBorder(20, 24, 20, 24)));
        title.setForeground(Color.WHITE);
        hint.setForeground(new Color(171, 221, 255));
        ViewUtils.setFont(title, "Figtree Black", Font.PLAIN, 18, 0.028);
        ViewUtils.setFont(hint, "Figtree SemiBold", Font.PLAIN, 13, 0.018);
        add(title, BorderLayout.NORTH);
        add(hint, BorderLayout.CENTER);
        setProfilesAvailable(profilesAvailable);
    }

    public void setProfilesAvailable(boolean available) {
        title.setText(available ? "No profile selected" : "No profiles to display");
        hint.setText(available ? "Choose a saved profile in View Profiles."
                : "Create a profile to start tracking your stats.");
    }
}
