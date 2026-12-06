package view.swing_assets;

import entity.PlayerProfile;
import interface_adapters.settings.SettingsViewModel;
import use_case.profile.ProfilePreview;
import view.ViewUtils;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;

/** Scrollable list of saved profiles, with a button for each profile. */
public final class ViewProfilesPanel extends JPanel {
    public ViewProfilesPanel(List<ProfilePreview> profiles, Consumer<String> selectProfile) {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        for (ProfilePreview preview : profiles) {
            PlayerProfile profile = preview.getProfile();
            String name = profile.getName().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
            String caption = "<html><b>" + name + "</b><br>Chips: " + profile.getChips()
                    + " &nbsp; Hands played: " + preview.getHandsPlayed() + "</html>";
            JButton row = new JButton(caption,
                    ViewUtils.profileIcon(profile.getPhoto(), SettingsViewModel.USER_PFP, 48));
            row.setHorizontalAlignment(SwingConstants.LEADING);
            row.setIconTextGap(12);
            row.setToolTipText("Profile ID: " + profile.getId());
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
            row.addActionListener(event -> selectProfile.accept(profile.getId()));
            rows.add(row);
        }
        if (profiles.isEmpty()) {
            rows.add(new JLabel("No saved profiles yet."));
        }

        JScrollPane scroll = new JScrollPane(rows);
        scroll.setPreferredSize(new Dimension(420, 320));
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        add(scroll, BorderLayout.CENTER);
    }
}
