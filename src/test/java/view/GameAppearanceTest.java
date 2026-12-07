package view;

import data_access.FilePlayerProfileGateway;
import interface_adapters.ViewManagerModel;
import interface_adapters.customized.CustomizeController;
import interface_adapters.customized.CustomizePresenter;
import interface_adapters.customized.CustomizeViewModel;
import interface_adapters.game.GameViewModel;
import entity.HandCategory;
import use_case.customize.CustomizeInteractor;
import use_case.view_stats.GameHistoryGateway.Outcome;
import use_case.view_stats.HandResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.profile.LocalProfileSession;
import view.swing_assets.CardLabel;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.JToggleButton;
import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GameAppearanceTest {
    @Test
    void changingAppearanceRefreshesTheTableAndExistingHiddenCards(@TempDir Path directory) throws Exception {
        FilePlayerProfileGateway files = new FilePlayerProfileGateway(directory);
        LocalProfileSession profiles = new LocalProfileSession(files, "/Users/Player.png", 5600);
        profiles.open("alice", "Alice", null);
        files.saveResult("alice", "loss", 1, new HandResult(Outcome.LOSS, -10, HandCategory.TWO_PAIR), 5590);
        files.saveResult("alice", "win", 2, new HandResult(Outcome.WIN, 6410, HandCategory.STRAIGHT), 12000);
        SwingUtilities.invokeAndWait(() -> {
            CustomizeViewModel appearance = new CustomizeViewModel();
            GameView view = new GameView(new GameViewModel(), appearance);
            JLabel table = Arrays.stream(view.getComponents())
                    .filter(JLabel.class::isInstance).map(JLabel.class::cast)
                    .filter(label -> label.getIcon() != null && label.getWidth() > ViewUtils.getScreenWidth() / 2)
                    .findFirst().orElseThrow();
            CardLabel card = Arrays.stream(view.getComponents())
                    .filter(CardLabel.class::isInstance).map(CardLabel.class::cast)
                    .findFirst().orElseThrow();
            card.updateStatus("hidden");
            var originalTable = table.getIcon();
            var originalPosition = table.getLocation();
            int originalWidth = table.getWidth();
            var originalBack = card.getIcon();
            assertNotNull(originalBack);

            CustomizePresenter presenter = new CustomizePresenter(appearance, new ViewManagerModel());
            CustomizeInteractor interactor = new CustomizeInteractor(profiles, files, presenter);
            CustomizeController controller = new CustomizeController(presenter, interactor);
            CustomizeView menu = new CustomizeView(controller, appearance);
            JToggleButton greenTable = option(menu, "Tables", "Green");
            JToggleButton redBack = option(menu, "Card backs", "Red");
            assertTrue(greenTable.isSelected());
            assertTrue(redBack.isSelected());
            JToggleButton blueTable = option(menu, "Tables", "Blue");
            JToggleButton pinkBack = option(menu, "Card backs", "Pink");
            assertFalse(blueTable.isEnabled());
            assertFalse(pinkBack.isEnabled());
            pinkBack.doClick(0);
            assertTrue(redBack.isSelected());
            controller.refreshUnlocks();
            assertFalse(option(menu, "Card backs", "Blue").isEnabled());
            controller.selectCardBack(CustomizeViewModel.CardBack.BLUE);
            assertTrue(redBack.isSelected());
            assertTrue(blueTable.isEnabled());
            assertTrue(pinkBack.isEnabled());
            blueTable.doClick(0);
            pinkBack.doClick(0);
            assertTrue(blueTable.isSelected());
            assertTrue(pinkBack.isSelected());
            assertFalse(greenTable.isSelected());
            assertFalse(redBack.isSelected());

            assertNotNull(table.getIcon());
            assertNotSame(originalTable, table.getIcon());
            assertEquals(originalPosition, table.getLocation());
            assertEquals(originalWidth, table.getWidth());
            assertNotNull(card.getIcon());
            assertNotSame(originalBack, card.getIcon());
        });

        files.updateProfile("alice", "Alicia", "/new.png");
        files.saveResult("alice", "later-loss", 3, Outcome.LOSS, 11999);
        FilePlayerProfileGateway reopened = new FilePlayerProfileGateway(directory);
        LocalProfileSession restarted = new LocalProfileSession(reopened, "/Users/Player.png", 5600);
        var saved = restarted.select("alice");
        assertEquals("blue", saved.getAppearance().getTable());
        assertEquals("pink", saved.getAppearance().getCardBack());
        assertEquals("Alicia", saved.getName());
        assertEquals(3, reopened.findRecentHands("alice", 10).size());

        CustomizeViewModel restored = new CustomizeViewModel();
        CustomizeInteractor restoredInteractor = new CustomizeInteractor(restarted, reopened,
                new CustomizePresenter(restored, new ViewManagerModel()));
        restoredInteractor.refreshUnlocks();
        assertEquals(CustomizeViewModel.Table.GREEN, restored.getTable());
        assertEquals(CustomizeViewModel.CardBack.PINK, restored.getCardBack());
        reopened.saveResult("alice", "back-above-threshold", 4, Outcome.WIN, 12000);
        restoredInteractor.refreshUnlocks();
        assertEquals(CustomizeViewModel.Table.BLUE, restored.getTable());
        restarted.open("bob", "Bob", null);
        restoredInteractor.refreshUnlocks();
        assertEquals(CustomizeViewModel.Table.GREEN, restored.getTable());
        assertEquals(CustomizeViewModel.CardBack.RED, restored.getCardBack());
    }

    private static JToggleButton option(Container menu, String section, String color) {
        return descendants(menu)
                .filter(JToggleButton.class::isInstance)
                .map(JToggleButton.class::cast)
                .filter(button -> button.getAccessibleContext().getAccessibleName().equals(section + " — " + color))
                .findFirst().orElseThrow();
    }

    private static java.util.stream.Stream<Component> descendants(Component component) {
        if (component instanceof Container) {
            return java.util.stream.Stream.concat(java.util.stream.Stream.of(component),
                    Arrays.stream(((Container) component).getComponents()).flatMap(GameAppearanceTest::descendants));
        }
        return java.util.stream.Stream.of(component);
    }
}
