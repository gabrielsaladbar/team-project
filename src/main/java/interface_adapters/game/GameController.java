package interface_adapters.game;

import entity.ActionType;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingWorker;
import use_case.player_action.PlayerActionInputBoundary;
import use_case.player_action.PlayerActionInputData;
import use_case.start_hand.StartHandInputBoundary;
import use_case.start_hand.StartHandInputData;

/**
 * Turns button clicks on the game screen into calls to the start hand and
 * player action use cases.
 */
public class GameController {

    private final StartHandInputBoundary startHandInteractor;
    private final PlayerActionInputBoundary playerActionInteractor;
    private final GameViewModel gameViewModel;
    private final boolean runInBackground;
    private boolean busy = false;

    /**
     * Creates a controller that runs each use case straight away on the calling thread.
     */
    public GameController(StartHandInputBoundary startHandInteractor,
                          PlayerActionInputBoundary playerActionInteractor,
                          GameViewModel gameViewModel) {
        this(startHandInteractor, playerActionInteractor, gameViewModel, false);
    }

    /**
     * Creates a controller.
     *
     * @param runInBackground true to run the use cases on a background thread, so the
     *                        window does not freeze while the bots ask the odds API
     */
    public GameController(StartHandInputBoundary startHandInteractor,
                          PlayerActionInputBoundary playerActionInteractor,
                          GameViewModel gameViewModel, boolean runInBackground) {
        this.startHandInteractor = startHandInteractor;
        this.playerActionInteractor = playerActionInteractor;
        this.gameViewModel = gameViewModel;
        this.runInBackground = runInBackground;
    }

    /**
     * Starts a new game using the settings chosen in the lobby.
     * The small blind is the lobby's minimum bet and the big blind is twice that.
     */
    public void gameStarted() {
        if (busy) {
            return;
        }
        gameViewModel.setTurnState("starting");
        String name = gameViewModel.getName();
        int numberOfBots = gameViewModel.getPlayers() - 1;
        int startingChips = gameViewModel.getChipsHeld();
        int smallBlind = gameViewModel.getChipValues().get(0);
        int bigBlind = smallBlind * 2;
        runStartHand(new StartHandInputData(name, numberOfBots, startingChips, smallBlind, bigBlind));
    }

    /**
     * Deals the next hand of the current game.
     */
    public void nextHand() {
        runStartHand(StartHandInputData.nextHand());
    }

    /** Checks for the human player. */
    public void playerCheck() {
        runPlayerAction(new PlayerActionInputData(ActionType.CHECK, 0), false);
    }

    /** Calls the current bet for the human player. */
    public void playerCall() {
        runPlayerAction(new PlayerActionInputData(ActionType.CALL, 0), false);
    }

    /**
     * Raises by putting the given number of chips in. The use case wants the total
     * bet to raise to, so the chips already bet this round are added on.
     *
     * @param amount the chips being added to the bet
     */
    public void playerRaise(int amount) {
        int raiseTo = gameViewModel.getPlayerCurrentBet() + amount;
        runPlayerAction(new PlayerActionInputData(ActionType.RAISE, raiseTo), false);
    }

    /**
     * Raises using the chips selected by the player.
     *
     * @param betChips how many of each chip value were selected
     * @param totalAmount the chips being added to the bet
     */
    public void playerRaise(Map<Integer, Integer> betChips, int totalAmount) {
        if (busy) {
            return;
        }
        gameViewModel.setRaiseSelection(betChips, totalAmount);
        int raiseTo = gameViewModel.getPlayerCurrentBet() + totalAmount;
        // The selection is cleared once the presenter has used it.
        runPlayerAction(new PlayerActionInputData(ActionType.RAISE, raiseTo), true);
    }

    /**
     * Re-raises after another player has raised. Works the same as a raise.
     *
     * @param amount the chips being added to the bet
     */
    public void playerReraise(int amount) {
        playerRaise(amount);
    }

    /**
     * Re-raises using the chips selected by the player. Works the same as a raise.
     *
     * @param betChips how many of each chip value were selected
     * @param totalAmount the chips being added to the bet
     */
    public void playerReraise(Map<Integer, Integer> betChips, int totalAmount) {
        playerRaise(betChips, totalAmount);
    }

    /** Folds for the human player. */
    public void playerFold() {
        runPlayerAction(new PlayerActionInputData(ActionType.FOLD, 0), false);
    }

    private void runStartHand(final StartHandInputData inputData) {
        if (!runInBackground) {
            startHandInteractor.execute(inputData);
            return;
        }
        if (busy) {
            return;
        }
        busy = true;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                startHandInteractor.execute(inputData);
                return null;
            }

            @Override
            protected void done() {
                finishBackgroundWork(this, false);
            }
        }.execute();
    }

    /**
     * Runs the player action use case. Clicks that arrive while an earlier move is
     * still being worked out are ignored.
     */
    private void runPlayerAction(final PlayerActionInputData inputData, final boolean clearRaiseSelection) {
        if (!runInBackground) {
            try {
                playerActionInteractor.execute(inputData);
            } finally {
                if (clearRaiseSelection) {
                    gameViewModel.setRaiseSelection(new HashMap<Integer, Integer>(), 0);
                }
            }
            return;
        }
        if (busy) {
            return;
        }
        busy = true;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                playerActionInteractor.execute(inputData);
                return null;
            }

            @Override
            protected void done() {
                finishBackgroundWork(this, clearRaiseSelection);
            }
        }.execute();
    }

    /**
     * Runs on the Swing thread once a background use case call has finished.
     */
    private void finishBackgroundWork(SwingWorker<Void, Void> worker, boolean clearRaiseSelection) {
        busy = false;
        if (clearRaiseSelection) {
            gameViewModel.setRaiseSelection(new HashMap<Integer, Integer>(), 0);
        }
        try {
            worker.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            Logger.getLogger(GameController.class.getName()).log(Level.SEVERE, "Game move failed", e.getCause());
            gameViewModel.setMessage("Something went wrong: " + e.getCause().getMessage());
        }
    }
}
