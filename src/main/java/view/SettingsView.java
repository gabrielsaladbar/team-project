package view;

import entity.PlayerProfile;
import interface_adapters.settings.SettingsController;
import interface_adapters.settings.SettingsViewModel;
import use_case.profile.ProfilePreview;
import view.swing_assets.ViewProfilesPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.filechooser.FileNameExtensionFilter;

public class SettingsView extends JPanel implements ActionListener {

    private SettingsController settingsController;

    private final JButton returnButton;
    private final JLabel username = new JLabel();
    private final JLabel playerId = new JLabel();
    private final JLabel chips = new JLabel();
    private final JLabel profilePicture = new JLabel();
    private final JLabel profileError = new JLabel();

    public SettingsView(SettingsViewModel settingsViewModel) {
        this.settingsController = null;
        this.setLayout(null);

        JLabel statsTitle = new JLabel("STATS");
        ViewUtils.setFont(statsTitle, "Figtree Black", Font.PLAIN, 28, 0.08);
        ViewUtils.setRelativeBounds(statsTitle, 0.02, 0.02, 1, 0.1);
        statsTitle.setForeground(Color.white);

        JLabel settingsTitle = new JLabel("SETTINGS", SwingConstants.CENTER);
        ViewUtils.setFont(settingsTitle, "Figtree Black", Font.PLAIN, 28, 0.08);
        settingsTitle.setForeground(Color.white);

        JPanel settingsPanel = new JPanel(null);
        ViewUtils.setRelativeBounds(settingsPanel, 0.65, 0, 0.35, 1);
        settingsPanel.setBackground(new Color(5, 5, 5));
        ViewUtils.setRelativeBounds(settingsTitle, 0, 0.02, 0.35, 0.1);
        settingsPanel.add(settingsTitle);
        settingsPanel.add(createProfileForm());

        JPanel statsPanel = new JPanel();
        ViewUtils.setRelativeBounds(statsPanel, 0, 0, 0.65, 1);
        statsPanel.setBackground(new Color(5, 5, 10));


        JLabel statsSummary = new JLabel();
        ViewUtils.setFont(statsSummary, "Figtree SemiBold", Font.PLAIN, 16, 0.025);
        ViewUtils.setRelativeBounds(statsSummary, 0.05, 0.37, 0.59, 0.31);
        statsSummary.setForeground(new Color(171, 221, 255));
        settingsViewModel.addStatsListener(event -> {
            String text = (String) event.getNewValue();
            text = text.replace(" | Last 5:", "\nLast 5:");
            statsSummary.setText(text.contains("\n") ? "<html>" + text.replace("\n", "<br>") + "</html>" : text);
        });

        returnButton = new JButton("<- Return");
        ViewUtils.setFont(returnButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(returnButton, 0.02, 0.88, 0.2, 0.1);
        returnButton.setFocusPainted(false);
        returnButton.setForeground(Color.white);
        returnButton.setBackground(new Color(196, 43, 64));
        returnButton.addActionListener(this);
        returnButton.setBorder(BorderFactory.createLineBorder(Color.white, 2));

        ViewUtils.setRelativeSquareBounds(profilePicture, 0.04, 0.17, 0.15);
        profilePicture.setHorizontalAlignment(SwingConstants.CENTER);
        profilePicture.setBorder(BorderFactory.createLineBorder(Color.white, 6));

        ViewUtils.setFont(username, "Figtree SemiBold", Font.PLAIN, 24, 0.045);
        ViewUtils.setRelativeBounds(username, 0.19, 0.15, 0.45, 0.075);
        username.setForeground(new Color(171, 221, 255));
        ViewUtils.setRelativeBounds(playerId, 0.19, 0.23, 0.45, 0.06);
        ViewUtils.setRelativeBounds(chips, 0.19, 0.29, 0.45, 0.06);
        for (JLabel label : new JLabel[] {playerId, chips}) {
            ViewUtils.setFont(label, "Figtree SemiBold", Font.PLAIN, 16, 0.028);
            label.setForeground(Color.WHITE);
            add(label);
        }
        showProfile(settingsViewModel.getProfile());
        settingsViewModel.addProfileListener(event -> showProfile((PlayerProfile) event.getNewValue()));
        settingsViewModel.addProfileErrorListener(event -> profileError.setText((String) event.getNewValue()));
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

    private JPanel createProfileForm() {
        JTextField idField = new JTextField();
        JTextField nameField = new JTextField();
        JTextField photoField = new JTextField();
        JButton browse = new JButton("Choose photo");
        browse.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Profile images", "png", "jpg", "jpeg", "gif"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                photoField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        JPanel photoRow = new JPanel(new BorderLayout(4, 0));
        photoRow.add(photoField, BorderLayout.CENTER);
        photoRow.add(browse, BorderLayout.EAST);

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.setOpaque(false);
        ViewUtils.setRelativeBounds(form, 0.025, 0.20, 0.30, 0.48);
        form.add(fieldLabel("Profile ID", idField));
        form.add(idField);
        form.add(fieldLabel("Display name for a new profile", nameField));
        form.add(nameField);
        form.add(fieldLabel("Photo for a new profile (optional)", photoField));
        form.add(photoRow);
        JButton open = new JButton("Open or create profile");
        open.addActionListener(event ->
                settingsController.openProfile(idField.getText(), nameField.getText(), photoField.getText()));
        form.add(open);
        JButton viewProfiles = new JButton("View Profiles");
        viewProfiles.addActionListener(event -> showSavedProfiles(viewProfiles));
        form.add(viewProfiles);
        profileError.setForeground(new Color(255, 175, 175));
        form.add(profileError);
        return form;
    }

    private void showSavedProfiles(JButton button) {
        button.setEnabled(false);
        new SwingWorker<List<ProfilePreview>, Void>() {
            @Override
            protected List<ProfilePreview> doInBackground() throws Exception {
                return settingsController.listProfiles();
            }

            @Override
            protected void done() {
                button.setEnabled(true);
                try {
                    List<ProfilePreview> profiles = get();
                    if (isShowing()) {
                        openProfilesDialog(profiles);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    if (isShowing()) {
                        JOptionPane.showMessageDialog(SettingsView.this, "Couldn't load saved profiles.",
                                "View Profiles", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        }.execute();
    }

    private void openProfilesDialog(List<ProfilePreview> profiles) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "View Profiles", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setContentPane(new ViewProfilesPanel(profiles, playerId -> {
            if (settingsController.selectProfile(playerId)) {
                dialog.dispose();
            } else {
                JOptionPane.showMessageDialog(dialog, "Couldn't open that saved profile.",
                        "View Profiles", JOptionPane.ERROR_MESSAGE);
            }
        }));
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static JLabel fieldLabel(String caption, JTextField field) {
        JLabel label = new JLabel(caption);
        label.setLabelFor(field);
        label.setForeground(Color.WHITE);
        return label;
    }

    private void showProfile(PlayerProfile profile) {
        username.setText(profile == null ? SettingsViewModel.USER_NAME : profile.getName());
        playerId.setText(profile == null ? "" : "ID: " + profile.getId());
        chips.setText(profile == null ? "" : "Chips: " + profile.getChips());
        String reference = profile == null ? SettingsViewModel.USER_PFP : profile.getPhoto();
        profilePicture.setIcon(ViewUtils.profileIcon(reference, SettingsViewModel.USER_PFP,
                profilePicture.getWidth() - 12));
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
