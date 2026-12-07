package use_case.view_stats;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import interface_adapters.view_stats.ViewStatsController;
import interface_adapters.view_stats.ViewStatsPresenter;
import org.junit.jupiter.api.Test;
import use_case.view_stats.GameHistoryGateway.Outcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static use_case.view_stats.GameHistoryGateway.Outcome.*;

class ViewStatsTest {

    @Test
    void twoOldWinsCountOnlyTowardLifetimeRate() {
        // Games are newest first. The last two entries are the oldest.
        assertEquals("All-time win rate: 42% (5 of 12 hands won)\n"
                        + "Hands played: 12 (5 W / 6 L / 1 T)\n"
                        + "Win rate (last 10 hands): 30% (3 of 10 hands won)\n"
                        + "Win rate (last 5 hands): 40% (2 of 5 hands won)",
                display(WIN, LOSS, TIE, WIN, LOSS, LOSS, WIN, LOSS, LOSS, LOSS, WIN, WIN));
    }

    @Test
    void exactlyTenGamesUseTheSameWindow() {
        assertEquals("All-time win rate: 20% (2 of 10 hands won)\n"
                        + "Hands played: 10 (2 W / 7 L / 1 T)\n"
                        + "Win rate (last 5 hands): 40% (2 of 5 hands won)",
                display(WIN, LOSS, WIN, TIE, LOSS, LOSS, LOSS, LOSS, LOSS, LOSS));
    }

    @Test
    void tieCountsAsPlayedAndOneThirdRoundsTo33Percent() {
        assertEquals("All-time win rate: 33% (1 of 3 hands won)\nHands played: 3 (1 W / 1 L / 1 T)",
                display(WIN, TIE, LOSS));
    }

    @Test
    void oneWinUsesSingularHandAnd100Percent() {
        assertEquals("All-time win rate: 100% (1 of 1 hand won)\nHands played: 1 (1 W / 0 L / 0 T)", display(WIN));
    }

    @Test
    void oneTieMeansZeroWinsInOneCompletedGame() {
        assertEquals("All-time win rate: 0% (0 of 1 hand won)\nHands played: 1 (0 W / 0 L / 1 T)", display(TIE));
    }

    @Test
    void newPlayerSeesAnInvitationToPlay() {
        assertEquals("Play a game to see your statistics.", display());
    }

    @Test
    void readFailureDisplaysTheHistoryError() {
        GameHistoryGateway broken = (id, limit) -> {
            throw new IOException("Test read error");
        };

        assertEquals("Couldn't load your game history. Please try again.",
                displayFrom(broken));
    }

    private String display(Outcome... newestFirst) {
        List<Outcome> games = List.of(newestFirst);
        return displayFrom((id, limit) -> {
            assertEquals("alice", id);
            return games.subList(0, Math.min(limit, games.size()));
        });
    }

    private String displayFrom(GameHistoryGateway history) {
        AtomicReference<String> text = new AtomicReference<>();
        ViewStatsPresenter presenter = new ViewStatsPresenter(text::set);
        ViewStatsInteractor interactor = new ViewStatsInteractor(history, presenter);
        new ViewStatsController(interactor).viewStats("alice");
        return text.get();
    }
}
