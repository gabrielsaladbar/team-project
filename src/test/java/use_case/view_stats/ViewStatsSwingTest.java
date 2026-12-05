package use_case.view_stats;

import java.awt.BorderLayout;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import main.view.ViewStatsPanel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static use_case.view_stats.GameHistoryGateway.Outcome.*;

class ViewStatsSwingTest {
    @Test
    void clickLoadsAliceOffTheUiThreadAndShowsHerWinRate() throws Exception {
        GameHistoryGateway history = (id, limit) -> {
            assertEquals("alice", id);
            assertFalse(SwingUtilities.isEventDispatchThread());
            return List.of(WIN, LOSS, TIE);
        };
        assertEquals("All time 1/3 (33%) | Last 3 games 1/3 (33%)", clickAndWait(history));
    }

    @Test
    void clickWithNoFinishedGamesShowsTheNewPlayerMessage() throws Exception {
        assertEquals("Play a game to see your statistics.", clickAndWait((id, limit) -> List.of()));
    }

    @Test
    void failedReadShowsErrorAndEnablesAnotherClick() throws Exception {
        GameHistoryGateway broken = (id, limit) -> { throw new IOException("Test read error"); };
        assertEquals("Couldn't load your game history. Please try again.", clickAndWait(broken));
    }

    private String clickAndWait(GameHistoryGateway history) throws Exception {
        CompletableFuture<String> whenEnabledAgain = new CompletableFuture<>();
        SwingUtilities.invokeAndWait(() -> {
            JPanel panel = new ViewStatsPanel(history, "alice");
            BorderLayout layout = (BorderLayout) panel.getLayout();
            JButton button = (JButton) layout.getLayoutComponent(BorderLayout.NORTH);
            JLabel label = (JLabel) layout.getLayoutComponent(BorderLayout.CENTER);
            button.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    whenEnabledAgain.complete(label.getText());
                }
            });
            assertEquals("My Statistics", button.getText());
            button.doClick(0);
            assertFalse(button.isEnabled());
        });
        return whenEnabledAgain.get(5, TimeUnit.SECONDS);
    }
}
