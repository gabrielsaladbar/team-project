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
        assertEquals("All time 5/12 (42%) | Last 10 games 3/10 (30%) | Last 5: 2/5 (40%)",
                display(WIN, LOSS, TIE, WIN, LOSS, LOSS, WIN, LOSS, LOSS, LOSS, WIN, WIN));
    }

    @Test
    void exactlyTenGamesUseTheSameWindow() {
        assertEquals("All time 2/10 (20%) | Last 10 games 2/10 (20%) | Last 5: 2/5 (40%)",
                display(WIN, LOSS, WIN, TIE, LOSS, LOSS, LOSS, LOSS, LOSS, LOSS));
    }

    @Test
    void tieCountsAsPlayedAndOneThirdRoundsTo33Percent() {
        assertEquals("All time 1/3 (33%) | Last 3 games 1/3 (33%) | Last 5: 1/3 (33%)",
                display(WIN, TIE, LOSS));
    }

    @Test
    void oneWinUsesSingularGameAnd100Percent() {
        assertEquals("All time 1/1 (100%) | Last 1 game 1/1 (100%) | Last 5: 1/1 (100%)", display(WIN));
    }

    @Test
    void oneTieMeansZeroWinsInOneCompletedGame() {
        assertEquals("All time 0/1 (0%) | Last 1 game 0/1 (0%) | Last 5: 0/1 (0%)", display(TIE));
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