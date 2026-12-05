package entity;

import java.util.Objects;
import java.util.stream.Collectors;

/** One accepted human decision, captured before chips or public cards change. */
public final class PlayerDecision {
    public final Stage street;
    public final ActionType action;
    public final String holeCards;
    public final String board;
    public final int opponents;
    public final int stack;
    public final int toCall;
    public final int priorAggressions;
    public final int lastRaiseIncrement;
    public final boolean canRaise;
    public final int raiseTo;
    public final Double winProbability;

    public PlayerDecision(Stage street, ActionType action, String holeCards, String board, int opponents,
                          int stack, int toCall, int priorAggressions, int lastRaiseIncrement,
                          boolean canRaise, int raiseTo, Double winProbability) {
        this.street = Objects.requireNonNull(street);
        this.action = Objects.requireNonNull(action);
        this.holeCards = Objects.requireNonNull(holeCards);
        this.board = Objects.requireNonNull(board);
        if (stack <= 0 || toCall < 0 || toCall > stack || opponents < 1 || opponents > 5
                || priorAggressions < 0 || lastRaiseIncrement < 0 || raiseTo < 0
                || (winProbability != null && (!Double.isFinite(winProbability)
                || winProbability < 0 || winProbability > 1))) {
            throw new IllegalArgumentException("Invalid decision context");
        }
        this.opponents = opponents;
        this.stack = stack;
        this.toCall = toCall;
        this.priorAggressions = priorAggressions;
        this.lastRaiseIncrement = lastRaiseIncrement;
        this.canRaise = canRaise;
        this.raiseTo = raiseTo;
        this.winProbability = winProbability;
    }

    public static PlayerDecision capture(Game game, ActionType action, int raiseTo) {
        Player human = game.getHumanPlayer();
        int opponents = (int) game.getPlayers().stream().filter(p -> p != human && !p.isFolded()).count();
        return new PlayerDecision(game.getStage(), action,
                human.getHoleCards().stream().map(Card::toString).collect(Collectors.joining()),
                game.getCommunityCards().stream().map(Card::toString).collect(Collectors.joining()),
                opponents, human.getChips(), Math.min(human.getChips(), game.getAmountToCall(human)),
                game.getStreetAggressions(), game.getLastRaiseIncrement(),
                (long) human.getChips() + human.getCurrentBet() >= game.getMinimumRaiseTo(),
                action == ActionType.RAISE ? raiseTo : 0, null);
    }

    public boolean facingRaise() {
        return toCall > 0 && priorAggressions >= (street == Stage.PRE_FLOP ? 1 : 2);
    }

    public boolean facingReraise() {
        return toCall > 0 && priorAggressions >= (street == Stage.PRE_FLOP ? 2 : 3);
    }

    public boolean canThreeBet() {
        return street == Stage.PRE_FLOP && priorAggressions == 1 && toCall > 0 && canRaise;
    }

    /** Compare a retried save against this observation, allowing an odds label added after settlement. */
    public boolean matchesRetry(PlayerDecision incoming) {
        return street == incoming.street && action == incoming.action && holeCards.equals(incoming.holeCards)
                && board.equals(incoming.board) && opponents == incoming.opponents && stack == incoming.stack
                && toCall == incoming.toCall && priorAggressions == incoming.priorAggressions
                && lastRaiseIncrement == incoming.lastRaiseIncrement && canRaise == incoming.canRaise
                && raiseTo == incoming.raiseTo
                && (incoming.winProbability == null || incoming.winProbability.equals(winProbability));
    }

    public PlayerDecision withProbability(double probability) {
        return new PlayerDecision(street, action, holeCards, board, opponents, stack, toCall,
                priorAggressions, lastRaiseIncrement, canRaise, raiseTo, probability);
    }
}
