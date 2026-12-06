package use_case.view_stats;

import entity.HandCategory;
import entity.PlayerDecision;
import java.util.List;
import java.util.Objects;
import use_case.view_stats.GameHistoryGateway.Outcome;

/** The human player's net chip change and the table's winning category at showdown. */
public final class HandResult {
    private final Outcome outcome;
    private final Integer netChipChange;
    private final HandCategory winningCategory;
    private final List<PlayerDecision> decisions;

    public HandResult(Outcome outcome, Integer netChipChange, HandCategory winningCategory) {
        this(outcome, netChipChange, winningCategory, List.of());
    }

    public HandResult(Outcome outcome, Integer netChipChange, HandCategory winningCategory,
                      List<PlayerDecision> decisions) {
        this.decisions = List.copyOf(decisions);
        this.outcome = Objects.requireNonNull(outcome);
        if (netChipChange == null && winningCategory != null) {
            throw new IllegalArgumentException("A measured hand needs a chip change.");
        }
        this.netChipChange = netChipChange;
        this.winningCategory = winningCategory;
    }

    public static HandResult outcomeOnly(Outcome outcome) {
        return new HandResult(outcome, null, null);
    }

    public List<PlayerDecision> getDecisions() { return decisions; }

    public Outcome getOutcome() {
        return outcome;
    }

    /** Null for a row written before chip changes were recorded. Zero is a measured result. */
    public Integer getNetChipChange() {
        return netChipChange;
    }

    /** Null for an uncontested pot or an older row without showdown details. */
    public HandCategory getWinningCategory() {
        return winningCategory;
    }
}
