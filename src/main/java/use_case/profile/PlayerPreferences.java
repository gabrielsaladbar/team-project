package use_case.profile;

import entity.ActionType;
import entity.PlayerDecision;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.Map;
import java.util.function.Predicate;
import use_case.view_stats.GameHistoryGateway.Outcome;
import use_case.view_stats.HandResult;

/** Read-only statistics from completed hands of one player, suitable for a bot or batch training. */
public final class PlayerPreferences {
    public enum OddsBand {
        UP_TO_20(.2), UP_TO_40(.4), UP_TO_60(.6), UP_TO_80(.8), UP_TO_90(.9), ABOVE_90(1);
        private final double upper;
        OddsBand(double upper) { this.upper = upper; }
        public static OddsBand of(double probability) {
            if (!Double.isFinite(probability) || probability < 0 || probability > 1) {
                throw new IllegalArgumentException("Expected probability in [0, 1]");
            }
            for (OddsBand band : values()) {
                if (probability <= band.upper) { return band; }
            }
            throw new AssertionError();
        }
    }

    public enum StackBand {
        UP_TO_25(.25), UP_TO_50(.5), UP_TO_75(.75), ABOVE_75(1);
        private final double upper;
        StackBand(double upper) { this.upper = upper; }
        static StackBand of(PlayerDecision decision) {
            double fraction = (double) decision.toCall / decision.stack;
            for (StackBand band : values()) {
                if (fraction <= band.upper) { return band; }
            }
            throw new IllegalArgumentException("Call exceeds available stack");
        }
    }

    public static final class Rate {
        public final int count;
        public final int opportunities;
        private Rate(int count, int opportunities) {
            this.count = count;
            this.opportunities = opportunities;
        }
        /** An empty sample is different from an observed rate of zero. */
        public OptionalDouble fraction() {
            return opportunities == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) count / opportunities);
        }
    }

    public static final class Actions {
        private final EnumMap<ActionType, Integer> counts = new EnumMap<>(ActionType.class);
        private int total;
        private long sumRaiseIncrements;
        private long sumCallCosts;
        private void add(PlayerDecision d) {
            counts.merge(d.action, 1, Integer::sum);
            total++;
            sumRaiseIncrements += d.lastRaiseIncrement;
            sumCallCosts += d.toCall;
        }
        public Rate rate(ActionType action) { return new Rate(counts.getOrDefault(action, 0), total); }
        /** For a raise-pressure group: mean increment over the previous highest bet, in chips. */
        public OptionalDouble meanRaiseIncrement() {
            return total == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) sumRaiseIncrements / total);
        }
        public OptionalDouble meanCostToCall() {
            return total == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) sumCallCosts / total);
        }
    }

    public final Rate allTimeWinRate;
    public final Rate lastFiveWinRate;
    public final Rate threeBetRate;
    public final int decisionsWithoutOdds;
    private final EnumMap<OddsBand, Actions> byOdds = new EnumMap<>(OddsBand.class);
    private final EnumMap<StackBand, Actions> byPressure = new EnumMap<>(StackBand.class);
    private final Actions reraises = new Actions();
    private final List<PlayerDecision> raisesFaced = new ArrayList<>();

    /** Expects complete hands newest first, as returned by GameHistoryGateway. */
    public PlayerPreferences(List<HandResult> hands) {
        allTimeWinRate = winRate(hands);
        lastFiveWinRate = winRate(hands.subList(0, Math.min(5, hands.size())));
        for (OddsBand band : OddsBand.values()) { byOdds.put(band, new Actions()); }
        for (StackBand band : StackBand.values()) { byPressure.put(band, new Actions()); }
        int unknown = 0;
        int chances = 0;
        int threeBets = 0;
        for (HandResult hand : hands) {
            for (PlayerDecision d : hand.getDecisions()) {
                if (d.winProbability == null) { unknown++; }
                else { byOdds.get(OddsBand.of(d.winProbability)).add(d); }
                if (d.facingRaise()) {
                    byPressure.get(StackBand.of(d)).add(d);
                    raisesFaced.add(d);
                }
                if (d.facingReraise()) { reraises.add(d); }
                if (d.canThreeBet()) {
                    chances++;
                    if (d.action == ActionType.RAISE) { threeBets++; }
                }
            }
        }
        decisionsWithoutOdds = unknown;
        threeBetRate = new Rate(threeBets, chances);
    }

    public static Rate winRate(List<HandResult> hands) {
        int wins = (int) hands.stream().filter(h -> h.getOutcome() == Outcome.WIN).count();
        return new Rate(wins, hands.size());
    }

    public Actions actionsAtOdds(OddsBand band) { return byOdds.get(band); }
    public Actions facingReraise() { return reraises; }
    public Actions facingPressure(StackBand band) { return byPressure.get(band); }

    public Actions facingMoreThanHalfStack() {
        return matchingRaises(d -> 2L * d.toCall > d.stack);
    }

    /** Evaluate explicit raise sizes in chips without assuming a monotonic fold response. */
    public Actions facingRaiseSize(int minChips, int maxChips) {
        if (minChips < 0 || maxChips < minChips) { throw new IllegalArgumentException("Invalid chip range"); }
        return matchingRaises(d -> d.lastRaiseIncrement >= minChips && d.lastRaiseIncrement <= maxChips);
    }

    private Actions matchingRaises(Predicate<PlayerDecision> matches) {
        Actions result = new Actions();
        raisesFaced.stream().filter(matches).forEach(result::add);
        return result;
    }

    /** Smallest observed exact chip increment with more than half folds at the requested sample size. */
    public OptionalInt firstRaiseSizeWithMajorityFolds(int minimumSamples) {
        return firstRaiseRangeWithMajorityFolds(1, minimumSamples);
    }

    /** Inclusive lower end of the first qualifying range: e.g. width 25 uses 1-25, 26-50, etc. */
    public OptionalInt firstRaiseRangeWithMajorityFolds(int width, int minimumSamples) {
        if (width < 1 || minimumSamples < 1) { throw new IllegalArgumentException("Expected positive counts"); }
        Map<Integer, Actions> sizes = new TreeMap<>();
        for (PlayerDecision d : raisesFaced) {
            int lower = 1 + (d.lastRaiseIncrement - 1) / width * width;
            sizes.computeIfAbsent(lower, ignored -> new Actions()).add(d);
        }
        for (Map.Entry<Integer, Actions> entry : sizes.entrySet()) {
            if (hasFoldMajority(entry.getValue(), minimumSamples)) { return OptionalInt.of(entry.getKey()); }
        }
        return OptionalInt.empty();
    }

    private static boolean hasFoldMajority(Actions actions, int minimumSamples) {
        Rate folds = actions.rate(ActionType.FOLD);
        return folds.opportunities >= minimumSamples && 2L * folds.count > folds.opportunities;
    }

    /** Smallest observed stack-pressure band with a strict fold majority and enough examples. */
    public Optional<StackBand> firstPressureWithMajorityFolds(int minimumSamples) {
        if (minimumSamples < 1) { throw new IllegalArgumentException("Expected at least one sample"); }
        for (StackBand band : StackBand.values()) {
            if (hasFoldMajority(facingPressure(band), minimumSamples)) {
                return Optional.of(band);
            }
        }
        return Optional.empty();
    }
}
