package use_case.view_stats;

import interface_adapters.ViewManagerModel;
import interface_adapters.lobby.LobbyViewModel;
import interface_adapters.main_menu.MainMenuController;
import interface_adapters.main_menu.MainMenuPresenter;
import interface_adapters.main_menu.MainMenuViewModel;
import interface_adapters.settings.SettingsController;
import interface_adapters.settings.SettingsPresenter;
import interface_adapters.settings.SettingsViewModel;
import interface_adapters.view_stats.ViewStatsController;
import interface_adapters.view_stats.ViewStatsPresenter;
import java.awt.CardLayout;
import java.awt.Component;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import view.MainMenuView;
import view.SettingsView;
import view.ViewManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static use_case.view_stats.GameHistoryGateway.Outcome.LOSS;
import static use_case.view_stats.GameHistoryGateway.Outcome.TIE;
import static use_case.view_stats.GameHistoryGateway.Outcome.WIN;

class ViewStatsSwingTest {
    private SettingsView settings;

    @Test
    void settingsButtonShowsTheCurrentPlayersWinRate() throws Exception {
        AtomicReference<String> requestedPlayer = new AtomicReference<>();
        clickSettingsAndCheckLabel((playerId, limit) -> {
            requestedPlayer.set(playerId);
            return List.of(WIN, LOSS, TIE);
        }, "<html>All time 1/3 (33%) | Last 3 games 1/3 (33%)<br>Last 5: 1/3 (33%)</html>");
        assertEquals("alice", requestedPlayer.get());
    }

    @Test
    void settingsButtonShowsTheNewPlayerMessageForAnEmptyHistory() throws Exception {
        clickSettingsAndCheckLabel((playerId, limit) -> List.of(),
                "Play a game to see your statistics.");
    }

    @Test
    void settingsButtonShowsAnErrorWhenHistoryCannotBeRead() throws Exception {
        clickSettingsAndCheckLabel((playerId, limit) -> {
            throw new IOException("Cannot read test history");
        }, "Couldn't load your game history. Please try again.");
    }

    private void clickSettingsAndCheckLabel(GameHistoryGateway history, String expected) throws Exception {
        CountDownLatch updated = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            CardLayout layout = new CardLayout();
            JPanel screens = new JPanel(layout);
            ViewManagerModel navigation = new ViewManagerModel();
            new ViewManager(screens, layout, navigation);
            MainMenuViewModel menuModel = new MainMenuViewModel();
            SettingsViewModel settingsModel = new SettingsViewModel();
            MainMenuView menu = new MainMenuView(menuModel);
            settings = new SettingsView(settingsModel);
            menu.setController(new MainMenuController(new MainMenuPresenter(
                    navigation, new LobbyViewModel(), settingsModel)));
            ViewStatsPresenter presenter = new ViewStatsPresenter(settingsModel::setStatsMessage);
            settings.setController(new SettingsController(
                    new SettingsPresenter(navigation, settingsModel, menuModel),
                    new ViewStatsController(new ViewStatsInteractor(history, presenter)), "alice"));
            settingsModel.addStatsListener(event -> updated.countDown());
            screens.add(menu, MainMenuViewModel.VIEW_NAME);
            screens.add(settings, SettingsViewModel.VIEW_NAME);
            assertFalse(settings.isVisible());

            menu.settingsButton.doClick(0);

            assertEquals(SettingsViewModel.VIEW_NAME, navigation.getActiveView());
            assertTrue(settings.isVisible());
        });
        assertTrue(updated.await(5, TimeUnit.SECONDS), "Opening Settings should refresh its statistics");
        SwingUtilities.invokeAndWait(() -> {
            for (Component component : settings.getComponents()) {
                if (component instanceof JLabel && expected.equals(((JLabel) component).getText())) {
                    assertTrue(component.isVisible());
                    return;
                }
            }
            fail("Missing statistics label: " + expected);
        });
    }
}
