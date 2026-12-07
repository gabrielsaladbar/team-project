package view;

import entity.PlayerProfile;
import interface_adapters.settings.SettingsController;
import interface_adapters.settings.SettingsViewModel;
import use_case.profile.ProfilePreview;
import view.swing_assets.NoProfilePanel;
import view.swing_assets.RecentHandsTable;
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
import javax.swing.text.View;

public class SettingsView extends JPanel implements ActionListener {

    private SettingsController settingsController;

    private final JButton returnButton;
    private final JLabel username = new JLabel();
    private final JLabel bricked = new JLabel("BRICKED");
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
        settingsPanel.add(createProfileEditor(settingsViewModel));

        JPanel statsPanel = new JPanel(new GridBagLayout());
        ViewUtils.setRelativeBounds(statsPanel, 0, 0, 0.65, 1);
        statsPanel.setBackground(new Color(5, 5, 10));
        NoProfilePanel noProfile = new NoProfilePanel(settingsViewModel.hasSavedProfiles());
        statsPanel.add(noProfile);
        settingsViewModel.addSavedProfilesListener(event ->
                noProfile.setProfilesAvailable((boolean) event.getNewValue()));

        JLabel statsSummary = new JLabel();
        ViewUtils.setFont(statsSummary, "Figtree SemiBold", Font.PLAIN, 16, 0.025);
        ViewUtils.setRelativeBounds(statsSummary, 0.04, 0.35, 0.55, 0.36);
        statsSummary.setForeground(new Color(171, 221, 255));
        statsSummary.setVerticalAlignment(SwingConstants.TOP);
        statsSummary.setOpaque(true);
        statsSummary.setBackground(new Color(24, 24, 28));
        statsSummary.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(62, 70, 86)),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));
        RecentHandsTable recentHands = new RecentHandsTable();
        recentHands.setVisible(false);
        settingsViewModel.addRecentHandsListener(event -> {
            recentHands.setHands(settingsViewModel.getRecentHands());
            recentHands.setVisible(!settingsViewModel.getRecentHands().isEmpty());
        });
        settingsViewModel.addStatsListener(event -> {
            String text = (String) event.getNewValue();
            statsSummary.setText(formatStats(text));
            statsSummary.setSize(statsSummary.getWidth(), statsSummary.getPreferredSize().height);
            int tableTop = statsSummary.getY() + statsSummary.getHeight() + 10;
            recentHands.setBounds(statsSummary.getX(), tableTop, statsSummary.getWidth(),
                    Math.max(0, (int) (ViewUtils.getScreenHeight() * 0.86) - tableTop));
            statsSummary.setVisible(!text.isEmpty());
            noProfile.setVisible(text.isEmpty() && settingsViewModel.getProfile() == null);
        });

        returnButton = new JButton("<- Return");
        ViewUtils.setFont(returnButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(returnButton, 0.02, 0.88, 0.2, 0.1);
        returnButton.setFocusPainted(false);
        returnButton.setForeground(Color.white);
        returnButton.setBackground(new Color(196, 43, 64));
        returnButton.addActionListener(this);
        returnButton.setBorder(BorderFactory.createLineBorder(Color.white, 2));

        JButton customizeButton = new JButton("Customize");
        ViewUtils.setFont(customizeButton, "Figtree Black", Font.BOLD, 28, 0.04);
        ViewUtils.setRelativeBounds(customizeButton, 0.23, 0.88, 0.2, 0.1);
        customizeButton.setFocusPainted(false);
        customizeButton.setForeground(Color.WHITE);
        customizeButton.setBackground(new Color(83, 79, 165));
        customizeButton.setBorder(BorderFactory.createLineBorder(Color.WHITE, 2));
        customizeButton.addActionListener(event -> settingsController.switchToCustomizeView());

        ViewUtils.setRelativeSquareBounds(profilePicture, 0.04, 0.17, 0.15);
        profilePicture.setHorizontalAlignment(SwingConstants.CENTER);
        profilePicture.setBorder(BorderFactory.createLineBorder(Color.white, 6));

        JPanel profileDetails = new JPanel(new GridLayout(3, 1));
        profileDetails.setOpaque(false);
        int detailsX = profilePicture.getX() + profilePicture.getWidth() + 16;
        profileDetails.setBounds(detailsX, profilePicture.getY(),
                (int) (ViewUtils.getScreenWidth() * 0.59) - detailsX, profilePicture.getHeight());
        ViewUtils.setFont(username, "Figtree SemiBold", Font.PLAIN, 20, 0.037);
        username.setForeground(new Color(171, 221, 255));
        JPanel nameRow = new JPanel();
        nameRow.setLayout(new BoxLayout(nameRow, BoxLayout.X_AXIS));
        nameRow.setOpaque(false);
        ViewUtils.setFont(bricked, "Figtree Black", Font.BOLD, 14, 0.025);
        bricked.setForeground(new Color(255, 72, 86));
        bricked.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
        nameRow.add(username);
        nameRow.add(bricked);
        profileDetails.add(nameRow);
        for (JLabel label : new JLabel[] {playerId, chips}) {
            ViewUtils.setFont(label, "Figtree SemiBold", Font.PLAIN, 14, 0.023);
            label.setForeground(Color.WHITE);
            profileDetails.add(label);
        }
        showProfile(settingsViewModel.getProfile());
        statsSummary.setVisible(settingsViewModel.getProfile() != null);
        noProfile.setVisible(settingsViewModel.getProfile() == null);
        settingsViewModel.addProfileListener(event -> {
            PlayerProfile profile = (PlayerProfile) event.getNewValue();
            showProfile(profile);
            statsSummary.setVisible(profile != null);
            noProfile.setVisible(profile == null);
        });
        settingsViewModel.addProfileErrorListener(event -> profileError.setText((String) event.getNewValue()));
        this.add(profileDetails);
        this.add(returnButton);
        this.add(customizeButton);

        this.add(statsSummary);
        this.add(recentHands);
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

    private static String formatStats(String text) {
        if (!text.contains(": ")) {
            return text;
        }
        StringBuilder html = new StringBuilder("<html>");
        String separator = "";
        for (String line : text.split("\n")) {
            html.append(separator);
            int delimiter = line.indexOf(": ");
            if (delimiter >= 0) {
                html.append("<b><font color='#ffffff'>").append(line, 0, delimiter + 1)
                        .append("</font></b> ").append(line.substring(delimiter + 2));
            } else {
                html.append(line);
            }
            separator = "<br>";
        }
        return html.append("</html>").toString();
    }

    private JPanel createProfileForm() {
        JTextField idField = new JTextField();  
        idField.setName("profileIdField");
        idField.setBackground(new Color(50, 50, 50));
        idField.setBorder(BorderFactory.createLineBorder(new Color(30, 30, 30),4));
        idField.setForeground(Color.white);
        ViewUtils.setFont(idField, "Figtree Medium", Font.PLAIN, 12, 0.015);
        JTextField nameField = new JTextField();
        nameField.setName("profileNameField");
        nameField.setBackground(new Color(50, 50, 50));
        nameField.setBorder(BorderFactory.createLineBorder(new Color(30, 30, 30),4));
        nameField.setForeground(Color.white);
        ViewUtils.setFont(nameField, "Figtree Medium", Font.PLAIN, 12, 0.015);
        JTextField photoField = new JTextField();
        photoField.setName("profilePhotoField");
        photoField.setBackground(new Color(50, 50, 50));
        photoField.setBorder(BorderFactory.createLineBorder(new Color(30, 30, 30),4));
        photoField.setForeground(Color.white);
        ViewUtils.setFont(photoField, "Figtree Medium", Font.PLAIN, 12, 0.015);
        JButton browse = new JButton("Choose Image");
        browse.setFocusPainted(false);
        browse.setBackground(new Color(20, 20, 50));
        browse.setForeground(Color.white);
        browse.setBorder(BorderFactory.createLineBorder(Color.white, 2));
        ViewUtils.setFont(browse, "Figtree Black", Font.PLAIN, 12, 0.02);
        Dimension browseSize = browse.getPreferredSize();
        browse.setPreferredSize(new Dimension((int) Math.round(browseSize.width * 1.2), browseSize.height));
        browse.addActionListener(event -> chooseImage(photoField));
        JPanel photoRow = new JPanel(new BorderLayout(4, 0));
        photoRow.setOpaque(false);
        photoRow.add(photoField, BorderLayout.CENTER);
        photoRow.add(browse, BorderLayout.EAST);

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.setOpaque(false);
        ViewUtils.setRelativeBounds(form, 0.025, 0.20, 0.30, 0.48);
        JLabel idLabel = fieldLabel("Desired Profile ID", idField);
        ViewUtils.setFont(idLabel, "Figtree SemiBold", Font.PLAIN, 12, 0.02);
        form.add(idLabel);
        form.add(idField);
        JLabel nameLabel = fieldLabel("Display name for new profile", nameField);
        ViewUtils.setFont(nameLabel, "Figtree SemiBold", Font.PLAIN, 12, 0.02);
        form.add(nameLabel);
        form.add(nameField);
        JLabel photoLabel = fieldLabel("Photo for new profile (Optional)", photoField);
        ViewUtils.setFont(photoLabel, "Figtree SemiBold", Font.PLAIN, 12, 0.02);
        form.add(photoLabel);
        form.add(photoRow);
        JButton open = new JButton("Create Profile");
        open.setName("openProfileButton");
        open.setFocusPainted(false);
        open.setBackground(new Color(15, 172, 154));
        open.setForeground(Color.white);
        ViewUtils.setFont(open, "Figtree Black", Font.PLAIN, 12, 0.02);
        open.setBorder(BorderFactory.createLineBorder(Color.white, 2));
        open.addActionListener(event ->
                settingsController.openProfile(idField.getText(), nameField.getText(), photoField.getText()));
        form.add(open);
        JButton viewProfiles = new JButton("View Profiles");
        viewProfiles.setFocusPainted(false);
        viewProfiles.setBackground(new Color(43, 175, 74));
        viewProfiles.setForeground(Color.white);
        viewProfiles.setBorder(BorderFactory.createLineBorder(Color.white, 2));
        ViewUtils.setFont(viewProfiles, "Figtree Black", Font.PLAIN, 12, 0.02);
        viewProfiles.addActionListener(event -> showSavedProfiles(viewProfiles));
        form.add(viewProfiles);
        profileError.setForeground(new Color(255, 175, 175));
        ViewUtils.setFont(profileError, "Figtree SemiBold", Font.PLAIN, 12, 0.03);
        form.add(profileError);
        return form;
    }

    private JPanel createProfileEditor(SettingsViewModel model) {
        JPanel editor = new JPanel(new GridLayout(4, 1, 0, 6));
        ViewUtils.setRelativeBounds(editor, 0.025, 0.70, 0.30, 0.29);
        editor.setBackground(new Color(24, 24, 28));
        editor.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel title = new JLabel("Edit Current Profile");
        title.setForeground(Color.WHITE);
        ViewUtils.setFont(title, "Figtree Black", Font.PLAIN, 14, 0.026);
        editor.add(title);

        JTextField name = new JTextField();
        name.setName("editProfileNameField");
        name.getAccessibleContext().setAccessibleName("Display name");
        JButton setName = new JButton("Set name");
        setName.setName("setProfileNameButton");
        setName.setBackground(new Color(20, 20, 50));
        styleEditorButton(setName);
        setName.addActionListener(event -> settingsController.setProfileName(name.getText()));
        editor.add(editorRow(name, setName));

        JTextField photo = new JTextField();
        photo.setName("editProfilePhotoField");
        photo.getAccessibleContext().setAccessibleName("Profile photo path");
        JButton choose = new JButton("Choose Image");
        choose.setBackground(new Color(20, 20, 50));
        styleEditorButton(choose);
        choose.addActionListener(event -> chooseImage(photo));
        JButton setPhoto = new JButton("Set Image");
        setPhoto.setName("setProfilePhotoButton");
        setPhoto.setBackground(new Color(20, 20, 50));
        styleEditorButton(setPhoto);
        setPhoto.addActionListener(event -> settingsController.setProfilePhoto(photo.getText()));
        editor.add(editorRow(photo, choose, setPhoto));

        JButton delete = new JButton("Delete profile");
        delete.setName("deleteProfileButton");
        delete.setBackground(new Color(196, 43, 64));
        styleEditorButton(delete);
        delete.addActionListener(event -> confirmProfileDeletion(model.getProfile()));
        editor.add(delete);

        for (JTextField field : new JTextField[] {name, photo}) {
            field.setBackground(new Color(50, 50, 50));
            field.setForeground(Color.WHITE);
            field.setCaretColor(Color.WHITE);
            field.setBorder(BorderFactory.createLineBorder(new Color(30, 30, 30),4));
            ViewUtils.setFont(field, "Figtree Medium", Font.PLAIN, 12, 0.015);
        }

        setEditorProfile(null, model.getProfile(), name, photo, setName, choose, setPhoto, delete);
        model.addProfileListener(event -> setEditorProfile((PlayerProfile) event.getOldValue(),
                (PlayerProfile) event.getNewValue(), name, photo, setName, choose, setPhoto, delete));
        return editor;
    }

    private static void styleEditorButton(JButton button) {
        button.setForeground(Color.WHITE);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.WHITE, 2),
                BorderFactory.createEmptyBorder(0, 6, 0, 6)));
        ViewUtils.setFont(button, "Figtree Black", Font.PLAIN, 12, 0.018);
    }

    private void confirmProfileDeletion(PlayerProfile profile) {
        Object[] options = {"Cancel", "Delete profile"};
        int choice = JOptionPane.showOptionDialog(this,
                "Permanently delete " + profile.getName() + " and the hands saved in this profile?",
                "Delete profile", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, options, options[0]);
        if (choice == 1) {
            settingsController.deleteProfile(profile.getId());
        }
    }

    private static JPanel editorRow(JTextField field, JButton... buttons) {
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.setOpaque(false);
        JPanel actions = new JPanel(new GridLayout(1, 0, 4, 0));
        actions.setOpaque(false);
        for (JButton button : buttons) {
            actions.add(button);
        }
        row.add(field, BorderLayout.CENTER);
        row.add(actions, BorderLayout.EAST);
        return row;
    }

    private static void setEditorProfile(PlayerProfile previous, PlayerProfile profile,
                                         JTextField name, JTextField photo, JButton... buttons) {
        boolean enabled = profile != null;
        name.setEnabled(enabled);
        photo.setEnabled(enabled);
        boolean switched = previous == null || !enabled || !previous.getId().equals(profile.getId());
        if (switched || !previous.getName().equals(profile.getName())) {
            name.setText(enabled ? profile.getName() : "");
        }
        if (switched || !previous.getPhoto().equals(profile.getPhoto())) {
            photo.setText(enabled ? profile.getPhoto() : "");
        }
        for (JButton button : buttons) {
            button.setEnabled(enabled);
        }
    }

    private void chooseImage(JTextField field) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Profile images", "png", "jpg", "jpeg", "gif"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().getAbsolutePath());
        }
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
        username.setVisible(profile != null);
        bricked.setVisible(profile != null && profile.getChips() < 10);
        playerId.setVisible(profile != null);
        chips.setVisible(profile != null);
        profilePicture.setVisible(profile != null);
        if (profile == null) {
            return;
        }
        username.setText(profile.getName());
        playerId.setText("ID: " + profile.getId());
        chips.setText("Chips: " + profile.getChips());
        profilePicture.setIcon(ViewUtils.profileIcon(profile.getPhoto(), SettingsViewModel.USER_PFP,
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
