package interface_adapters.view_stats;

import java.util.Locale;
import java.util.function.Consumer;
import use_case.view_stats.HandResult;
import use_case.view_stats.ViewStatsOutputBoundary;

public class ViewStatsPresenter implements ViewStatsOutputBoundary {
    private final Consumer<String> displayMessage;

    public ViewStatsPresenter(Consumer<String> displayMessage) {
        this.displayMessage = displayMessage;
    }

    @Override
    public void presentStats(int allWins, int allGames, int recentWins, int recentGames,
                             int fiveWins, int fivePlayed, HandResult latest, HandResult allTimeBest, HandResult recentBest) {
        if (allGames == 0) {
            displayMessage.accept("Play a game to see your statistics.");
            return;
        }

        long allPercent = Math.round(100.0 * allWins / allGames);
        long recentPercent = Math.round(100.0 * recentWins / recentGames);

        String rates = String.format(
                "All time %d/%d (%d%%) | Last %d %s %d/%d (%d%%)",
                allWins, allGames, allPercent,
                recentGames, recentGames == 1 ? "game" : "games",
                recentWins, recentGames, recentPercent);
        rates += String.format(" | Last 5: %d/%d (%d%%)", fiveWins, fivePlayed,
                Math.round(100.0 * fiveWins / fivePlayed));
        if (latest.getNetChipChange() == null && allTimeBest == null) {
            displayMessage.accept(rates);
            return;
        }
        String latestAmount = latest.getNetChipChange() == null ? "unavailable"
                : formatChips(latest.getNetChipChange());
        displayMessage.accept(String.join("\n", rates, "Last hand: " + latestAmount,
                "Biggest recorded gain (all time): " + describeGain(allTimeBest),
                "Biggest recorded gain (last " + recentGames + "): " + describeGain(recentBest)));
    }

    private static String describeGain(HandResult hand) {
        if (hand == null) {
            return "no recorded gain";
        }
        String category = hand.getWinningCategory() == null ? "won by folds"
                : hand.getWinningCategory().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return formatChips(hand.getNetChipChange()) + " (" + category + ")";
    }

    private static String formatChips(int change) {
        return (change > 0 ? "+" : "") + change + " chips";
    }

    @Override
    public void presentHistoryUnavailable() {
        displayMessage.accept("Couldn't load your game history. Please try again.");
    }
}
