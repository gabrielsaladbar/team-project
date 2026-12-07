package view;

import interface_adapters.customized.CustomizeViewModel;
import interface_adapters.game.GameViewModel;
import org.junit.jupiter.api.Test;
import view.swing_assets.CardLabel;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class GameAppearanceTest {
    @Test
    void changingAppearanceRefreshesTheTableAndExistingHiddenCards() throws Exception {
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

            appearance.setTable(CustomizeViewModel.Table.BLUE);
            appearance.setCardBack(CustomizeViewModel.CardBack.PINK);

            assertNotNull(table.getIcon());
            assertNotSame(originalTable, table.getIcon());
            assertEquals(originalPosition, table.getLocation());
            assertEquals(originalWidth, table.getWidth());
            assertNotNull(card.getIcon());
            assertNotSame(originalBack, card.getIcon());
        });
    }
}
