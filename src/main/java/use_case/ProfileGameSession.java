package use_case;

import entity.Game;
import entity.Player;
import entity.PlayerProfile;
import entity.Stage;
import java.io.IOException;
import java.util.function.Consumer;
import use_case.player_action.PlayerActionInputBoundary;
import use_case.player_action.PlayerActionInputData;
import use_case.start_hand.StartHandInputBoundary;
import use_case.start_hand.StartHandInputData;
import use_case.view_stats.GameHistoryGateway.Outcome;
import use_case.view_stats.HandResult;

/** Connects the selected profile to the existing start-hand and player-action use cases. */
public final class ProfileGameSession implements StartHandInputBoundary, PlayerActionInputBoundary {
    @FunctionalInterface
    public interface CurrentProfile {
        /** Returns the active profile, or null when no profile is selected. */
        PlayerProfile load() throws IOException;
    }

    @FunctionalInterface
    public interface HandResults {
        void save(String playerId, String handId, long finishedAtMillis, HandResult result, int chips)
                throws IOException;
    }

    @FunctionalInterface
    private interface PendingSave {
        void write() throws IOException;
    }

    private final GameDataAccessInterface games;
    private final StartHandInputBoundary startHand;
    private final PlayerActionInputBoundary playerAction;
    private final CurrentProfile profiles;
    private final HandResults results;
    private final Consumer<String> showError;
    private String seatedProfileId;
    private String lastQueuedHand;
    private PendingSave pending;

    public ProfileGameSession(GameDataAccessInterface games, StartHandInputBoundary startHand,
                              PlayerActionInputBoundary playerAction, CurrentProfile profiles,
                              HandResults results, Consumer<String> showError) {
        this.games = games;
        this.startHand = startHand;
        this.playerAction = playerAction;
        this.profiles = profiles;
        this.results = results;
        this.showError = showError;
    }

    @Override
    public void execute(StartHandInputData input) {
        if (!retryPendingSave()) {
            return;
        }
        if (input.isNextHand()) {
            startHand.execute(input);
        } else {
            PlayerProfile profile;
            try {
                profile = profiles.load();
            } catch (IOException error) {
                showError.accept("Could not open the player profile: " + error.getMessage());
                return;
            }
            if (profile == null) {
                showError.accept("Create or select a profile in Settings before playing.");
                return;
            }
            Game previous = games.getCurrentGame();
            startHand.execute(new StartHandInputData(profile.getName(), input.getNumberOfBots(),
                    input.getStartingChips(), input.getSmallBlind(), input.getBigBlind(), profile.getChips()));
            if (games.getCurrentGame() != previous) {
                seatedProfileId = profile.getId();
            }
        }
        saveIfSettled();
    }

    @Override
    public void execute(PlayerActionInputData input) {
        if (retryPendingSave()) {
            playerAction.execute(input);
            saveIfSettled();
        }
    }

    private void saveIfSettled() {
        Game game = games.getCurrentGame();
        if (game == null || game.getStage() != Stage.HAND_OVER || game.getHandId() == null
                || game.getHandId().equals(lastQueuedHand)) {
            return;
        }
        String playerId = seatedProfileId;
        String handId = game.getHandId();
        long finishedAt = System.currentTimeMillis();
        Player human = game.getHumanPlayer();
        Outcome outcome = GameStateOutputData.humanOutcome(human, game.getWinners());
        int chipsAfterPayout = human.getChips();
        int netChips = chipsAfterPayout - game.getHumanChipsBeforeBlinds();
        HandResult result = new HandResult(outcome, netChips, game.getWinningCategory(), game.getHumanDecisions());
        pending = () -> results.save(playerId, handId, finishedAt, result, chipsAfterPayout);
        lastQueuedHand = handId;
        retryPendingSave();
    }

    /** Before leaving the table or dealing again, finish any write that previously failed. */
    public boolean retryPendingSave() {
        if (pending != null) {
            try {
                pending.write();
                pending = null;
            } catch (IOException error) {
                showError.accept("Could not save the finished hand. Choose Next Hand or Exit to retry. "
                        + error.getMessage());
                return false;
            }
        }
        return true;
    }
}
