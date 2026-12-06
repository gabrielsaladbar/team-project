package interface_adapters.game;

import org.junit.jupiter.api.Test;
import use_case.player_action.PlayerActionInputBoundary;
import use_case.player_action.PlayerActionInputData;
import use_case.start_hand.StartHandInputBoundary;
import use_case.start_hand.StartHandInputData;

import javax.swing.SwingUtilities;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameControllerBackgroundTest {

    /** A slow player action: it waits until the test lets it finish. */
    private static class SlowPlayerAction implements PlayerActionInputBoundary {
        private final CountDownLatch release = new CountDownLatch(1);
        private final CountDownLatch finished = new CountDownLatch(1);
        private int calls = 0;
        private boolean ranOnSwingThread = true;

        @Override
        public void execute(PlayerActionInputData inputData) {
            calls++;
            ranOnSwingThread = SwingUtilities.isEventDispatchThread();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            finished.countDown();
        }
    }

    private static class UnusedStartHand implements StartHandInputBoundary {
        @Override
        public void execute(StartHandInputData inputData) {
        }
    }

    @Test
    void movesRunOffTheSwingThreadAndExtraClicksAreIgnored() throws Exception {
        final SlowPlayerAction action = new SlowPlayerAction();
        final GameController controller = new GameController(new UnusedStartHand(), action,
                new GameViewModel(), true);

        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                controller.playerCheck();
                // The first move is still running, so this click does nothing.
                controller.playerFold();
            }
        });
        action.release.countDown();
        assertTrue(action.finished.await(5, TimeUnit.SECONDS));

        assertEquals(1, action.calls);
        assertFalse(action.ranOnSwingThread);
    }
}
