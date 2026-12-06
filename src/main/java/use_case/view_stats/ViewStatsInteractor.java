package use_case.view_stats;

import java.io.IOException;
import java.util.List;
import use_case.view_stats.GameHistoryGateway.Outcome;

public class ViewStatsInteractor implements ViewStatsInputBoundary {
    private static final int RECENT_GAME_LIMIT = 10;
    private final GameHistoryGateway history;
    private final ViewStatsOutputBoundary presenter;

    public ViewStatsInteractor(GameHistoryGateway history, ViewStatsOutputBoundary presenter) {
        this.history = history;
        this.presenter = presenter;
    }

    @Override
    public void execute(String playerId) {
        try {
            List<HandResult> hands = history.findRecentHands(playerId, Integer.MAX_VALUE);
            List<HandResult> recent = hands.subList(0, Math.min(RECENT_GAME_LIMIT, hands.size()));
            int lastFive = Math.min(5, hands.size());
            presenter.presentStats(countWins(hands), hands.size(), countWins(recent), recent.size(),
                    countWins(hands.subList(0, lastFive)), lastFive,
                    hands.isEmpty() ? null : hands.get(0), biggestGain(hands), biggestGain(recent), hands);
        } catch (IOException exception) {
            presenter.presentHistoryUnavailable();
        }
    }

    private static int countWins(List<HandResult> hands) {
        return (int) hands.stream().filter(hand -> hand.getOutcome() == Outcome.WIN).count();
    }

    /** Hands arrive newest first, so equal gains keep the more recent hand. */
    private static HandResult biggestGain(List<HandResult> hands) {
        HandResult best = null;
        int highest = 0;
        for (HandResult hand : hands) {
            Integer gain = hand.getNetChipChange();
            if (gain != null && gain > highest) {
                best = hand;
                highest = gain;
            }
        }
        return best;
    }
}
