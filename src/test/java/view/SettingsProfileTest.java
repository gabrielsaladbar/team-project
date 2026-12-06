package view;

import data_access.FilePlayerProfileGateway;
import entity.HandCategory;
import use_case.view_stats.HandResult;
import entity.PlayerProfile;
import interface_adapters.ViewManagerModel;
import interface_adapters.main_menu.MainMenuViewModel;
import interface_adapters.settings.SettingsController;
import interface_adapters.settings.SettingsPresenter;
import interface_adapters.settings.SettingsViewModel;
import interface_adapters.view_stats.ViewStatsController;
import interface_adapters.view_stats.ViewStatsPresenter;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.profile.LocalProfileSession;
import use_case.view_stats.GameHistoryGateway.Outcome;
import use_case.view_stats.ViewStatsInteractor;
import view.swing_assets.ViewProfilesPanel;
import view.swing_assets.NoProfilePanel;

import static org.junit.jupiter.api.Assertions.*;

class SettingsProfileTest {
    @TempDir Path directory;
    private FilePlayerProfileGateway files;
    private SettingsView view;
    private SettingsController controller;

    @BeforeEach
    void openSettings() throws Exception {
        files = new FilePlayerProfileGateway(directory);
        LocalProfileSession profiles = new LocalProfileSession(files, SettingsViewModel.USER_PFP, 5600);
        profiles.open("player-1", "Alice", null);
        SwingUtilities.invokeAndWait(() -> {
            SettingsViewModel model = new SettingsViewModel();
            ViewStatsPresenter stats = new ViewStatsPresenter(model::setStatsMessage, model::setRecentHands);
            controller = new SettingsController(
                    new SettingsPresenter(new ViewManagerModel(), model, new MainMenuViewModel()),
                    new ViewStatsController(new ViewStatsInteractor(files, stats)), model, profiles);
            view = new SettingsView(model);
            view.setController(controller);
            controller.refreshStats();
        });
    }

    @Test
    void opensAnotherProfileWithItsPhotoAndRefreshesItsSettledBalance() throws Exception {
        Path photo = directory.resolve("landscape.png");
        ImageIO.write(new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB), "png", photo.toFile());
        SwingUtilities.invokeAndWait(() -> {
            label("Alice");
            enter("profileIdField", "bob-7");
            enter("profileNameField", "Bob, Jr.");
            enter("profilePhotoField", photo.toString());
            openButton().doClick(0);
            label("Bob, Jr.");
            label("ID: bob-7");
            label("Chips: 5600");
            label("Play a game to see your statistics.");
            JLabel avatar = find(JLabel.class, value -> value.getIcon() != null);
            assertTrue(avatar.getIcon().getIconWidth() > avatar.getIcon().getIconHeight());
        });
        assertEquals(photo.toString(), files.loadProfile("bob-7").getPhoto());
        files.saveResult("bob-7", "hand-1", 100L,
                new HandResult(Outcome.LOSS, -80, HandCategory.ONE_PAIR), 5520);
        SwingUtilities.invokeAndWait(() -> {
            controller.refreshStats();
            label("Chips: 5520");
            find(JLabel.class, value -> value.getText() != null
                    && value.getText().contains("0% (0 of 1 hand won)")
                    && value.getText().contains("-80 chips")
                    && value.getText().contains("no recorded gain"));
            JTable history = find(JTable.class, table -> table.getRowCount() == 1);
            assertEquals("Last hand", history.getValueAt(0, 0));
            assertEquals("-80", history.getValueAt(0, 2));
            enter("profileIdField", "player-1");
            openButton().doClick(0);
            label("Alice");
            label("Chips: 5600");
            label("Play a game to see your statistics.");
        });
    }

    @Test
    void emptyIdKeepsTheCurrentProfileAndDisplaysAnError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openButton().doClick(0);
            label("Enter a profile ID.");
            label("ID: player-1");
        });
    }

    @Test
    void savedProfileRowShowsPreviewAndSwitchesWithOneClick() throws Exception {
        files.openProfile(new PlayerProfile("bob", "Bob", SettingsViewModel.USER_PFP, 5600));
        files.saveResult("bob", "hand-1", 100L, Outcome.LOSS, 5520);
        var previews = controller.listProfiles();
        assertEquals(2, previews.size());

        SwingUtilities.invokeAndWait(() -> {
            ViewProfilesPanel picker = new ViewProfilesPanel(previews,
                    id -> assertTrue(controller.selectProfile(id)));
            JScrollPane scroll = (JScrollPane) picker.getComponent(0);
            Container rows = (Container) scroll.getViewport().getView();
            JButton bob = (JButton) rows.getComponent(1);
            assertTrue(bob.getText().contains("Bob"));
            assertTrue(bob.getText().contains("Chips: 5520"));
            assertTrue(bob.getText().contains("Hands played: 1"));
            assertNotNull(bob.getIcon());
            bob.doClick(0);
            controller.refreshStats();
            label("Bob");
            label("ID: bob");
            label("Chips: 5520");
        });
    }

    @Test
    void editsCurrentProfileAndKeepsItsSavedBalanceAndHistory() throws Exception {
        Path photo = directory.resolve("edited.png");
        ImageIO.write(new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB), "png", photo.toFile());
        files.saveResult("player-1", "hand-1", 100L, Outcome.LOSS, 5520);
        SwingUtilities.invokeAndWait(() -> {
            controller.refreshStats();
            enter("editProfileNameField", "Alice Updated");
            enter("editProfilePhotoField", photo.toString());
            find(JButton.class, button -> "setProfileNameButton".equals(button.getName())).doClick(0);
            label("Alice Updated");
            find(JButton.class, button -> "setProfilePhotoButton".equals(button.getName())).doClick(0);
            JLabel avatar = find(JLabel.class, value -> value.getIcon() != null);
            assertTrue(avatar.getIcon().getIconWidth() > avatar.getIcon().getIconHeight());
            label("Chips: 5520");
        });
        PlayerProfile saved = files.loadProfile("player-1");
        assertEquals("Alice Updated", saved.getName());
        assertEquals(photo.toString(), saved.getPhoto());
        assertEquals(5520, saved.getChips());
        assertEquals(java.util.List.of(Outcome.LOSS), files.findRecentOutcomes("player-1", 10));
    }

    @Test
    void deletingCurrentProfileSelectsAnotherAndCanLeaveTheListEmpty() throws Exception {
        files.openProfile(new PlayerProfile("bob", "Bob", SettingsViewModel.USER_PFP, 5600));
        SwingUtilities.invokeAndWait(() -> {
            controller.deleteProfile("player-1");
            label("ID: bob");
            controller.deleteProfile("bob");
            controller.refreshStats();
            assertFalse(find(JButton.class, button -> "deleteProfileButton".equals(button.getName())).isEnabled());
        });
        assertTrue(files.listProfiles().isEmpty());
    }

    @Test
    void showsTheEmptyStateThenSelectsTheOnlySavedProfile() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            controller.deleteProfile("player-1");
            assertTrue(label("No profiles to display").getParent().isVisible());
            assertFalse(label("Alice").isVisible());
        });
        files.openProfile(new PlayerProfile("bob", "Bob", SettingsViewModel.USER_PFP, 5600));
        SwingUtilities.invokeAndWait(() -> {
            controller.refreshStats();
            assertTrue(label("ID: bob").isVisible());
            assertFalse(find(NoProfilePanel.class, panel -> true).isVisible());
        });
        assertEquals(1, files.listProfiles().size());
    }

    private void enter(String fieldName, String text) {
        find(JTextField.class, field -> fieldName.equals(field.getName())).setText(text);
    }

    private JLabel label(String text) {
        return find(JLabel.class, value -> text.equals(value.getText()));
    }

    private JButton openButton() {
        return find(JButton.class, value -> "openProfileButton".equals(value.getName()));
    }

    private <T extends Component> T find(Class<T> type, Predicate<T> matches) {
        Deque<Component> components = new ArrayDeque<>();
        components.add(view);
        while (!components.isEmpty()) {
            Component component = components.removeFirst();
            if (type.isInstance(component) && matches.test(type.cast(component))) {
                return type.cast(component);
            }
            if (component instanceof Container) {
                components.addAll(Arrays.asList(((Container) component).getComponents()));
            }
        }
        throw new AssertionError("Expected Swing component was missing: " + type.getSimpleName());
    }
}
