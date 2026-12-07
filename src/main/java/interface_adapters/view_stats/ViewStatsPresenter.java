package interface_adapters.view_stats;

import java.util.Locale;
import java.util.List;
import java.util.function.Consumer;
import use_case.view_stats.HandResult;
import use_case.view_stats.GameHistoryGateway.Outcome;
import use_case.view_stats.ViewStatsOutputBoundary;

public class ViewStatsPresenter implements ViewStatsOutputBoundary {
    private final Consumer<String> displayMessage;
    private final Consumer<List<HandResult>> displayRecentHands;

    public ViewStatsPresenter(Consumer<String> displayMessage) {
        this(displayMessage, hands -> { });
    }

    public ViewStatsPresenter(Consumer<String> displayMessage, Consumer<List<HandResult>> displayRecentHands) {
        this.displayMessage = displayMessage;
        this.displayRecentHands = displayRecentHands;
    }

    @Override
    public void presentStats(int allWins, int allGames, int recentWins, int recentGames,
                             int fiveWins, int fivePlayed, HandResult latest, HandResult allTimeBest,
                             HandResult recentBest, List<HandResult> hands) {
        displayRecentHands.accept(List.copyOf(hands.subList(0, recentGames)));
        if (allGames == 0) {
            displayMessage.accept("Play a game to see your statistics.");
            return;
        }

        StringBuilder rates = new StringBuilder("All-time win rate: ").append(formatRate(allWins, allGames));
        long ties = hands.stream().filter(hand -> hand.getOutcome() == Outcome.TIE).count();
        rates.append("\nHands played: ").append(allGames).append(" (").append(allWins).append(" W / ")
                .append(allGames - allWins - ties).append(" L / ").append(ties).append(" T)");
        if (recentGames > 0 && recentGames < allGames) {
            rates.append("\nWin rate (last ").append(recentGames).append(" hands): ")
                    .append(formatRate(recentWins, recentGames));
        }
        if (fivePlayed > 0 && fivePlayed < allGames && fivePlayed != recentGames) {
            rates.append("\nWin rate (last ").append(fivePlayed).append(" hands): ")
                    .append(formatRate(fiveWins, fivePlayed));
        }
        long measured = hands.stream().filter(hand -> hand.getNetChipChange() != null).count();
        if (measured == 0) {
            displayMessage.accept(rates.toString());
            return;
        }
        String latestAmount = latest.getNetChipChange() == null ? "unavailable"
                : formatChips(latest.getNetChipChange());
        rates.append("\nLast hand: ").append(latestAmount)
                .append("\nNet chips (all time): ").append(describeNet(hands))
                .append("\nBest hand gain: ").append(describeGain(allTimeBest));
        int biggestLoss = hands.stream().map(HandResult::getNetChipChange).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).min().orElse(0);
        if (biggestLoss < 0) {
            rates.append("\nBiggest hand loss: ").append(formatChips(biggestLoss));
        }
        if (recentGames > 0 && recentGames < allGames) {
            rates.append("\nNet chips (last ").append(recentGames).append(" hands): ")
                    .append(describeNet(hands.subList(0, recentGames)));
            rates.append("\nBest gain (last ").append(recentGames).append(" hands): ")
                    .append(describeGain(recentBest));
        }
        displayMessage.accept(rates.toString());
    }

    private static String describeNet(List<HandResult> hands) {
        var changes = hands.stream().map(HandResult::getNetChipChange).filter(java.util.Objects::nonNull)
                .mapToLong(Integer::longValue).summaryStatistics();
        if (changes.getCount() == 0) {
            return "unavailable";
        }
        String total = formatChips(changes.getSum());
        return changes.getCount() == hands.size() ? total
                : total + " (" + changes.getCount() + " of " + hands.size() + " recorded)";
    }

    private static String formatRate(int wins, int hands) {
        return Math.round(100.0 * wins / hands) + "% (" + wins + " of " + hands + " "
                + (hands == 1 ? "hand" : "hands") + " won)";
    }

    private static String describeGain(HandResult hand) {
        if (hand == null) {
            return "no recorded gain";
        }
        String category = hand.getWinningCategory() == null ? "won by folds"
                : hand.getWinningCategory().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return formatChips(hand.getNetChipChange()) + " (" + category + ")";
    }

    private static String formatChips(long change) {
        return (change > 0 ? "+" : "") + change + " chips";
    }

    @Override
    public void presentHistoryUnavailable() {
        displayRecentHands.accept(List.of());
        displayMessage.accept("Couldn't load your game history. Please try again.");
    }
}
