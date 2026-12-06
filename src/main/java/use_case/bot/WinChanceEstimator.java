package use_case.bot;

import entity.Card;
import entity.HandEvaluator;
import entity.HandValue;
import entity.Rank;
import entity.Suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Estimates the chance of winning a hand by dealing out the unknown cards at random
 * many times and counting how often the hand wins. Used when the odds API is not
 * available.
 */
public class WinChanceEstimator {

    // Number of random deals per estimate: enough to be within a few percent, still fast.
    private static final int DEFAULT_TRIALS = 400;
    private static final int BOARD_SIZE = 5;

    private final Random random;
    private final int trials;
    private final HandEvaluator evaluator = new HandEvaluator();

    /**
     * Creates an estimator that deals 400 random runouts per estimate.
     *
     * @param random used to deal the unknown cards; pass a seeded Random in tests
     */
    public WinChanceEstimator(Random random) {
        this(random, DEFAULT_TRIALS);
    }

    /**
     * Creates an estimator with a chosen number of random runouts.
     *
     * @param random used to deal the unknown cards
     * @param trials how many runouts to deal per estimate
     */
    public WinChanceEstimator(Random random, int trials) {
        this.random = random;
        this.trials = trials;
    }

    /**
     * Estimates the chance of winning against the given number of opponents.
     * A split pot counts as a share of a win.
     *
     * @param holeCards the bot's two cards
     * @param board the community cards dealt so far (0 to 5)
     * @param opponents how many opponents are still in the hand (at least 1)
     * @return a number from 0.0 to 1.0
     */
    public double estimate(List<Card> holeCards, List<Card> board, int opponents) {
        List<Card> unknownCards = buildUnknownCards(holeCards, board);
        double wins = 0;

        for (int trial = 0; trial < trials; trial++) {
            // Shuffle only the front of the list: the cards this runout needs.
            int needed = opponents * 2 + (BOARD_SIZE - board.size());
            for (int i = 0; i < needed; i++) {
                int pick = i + random.nextInt(unknownCards.size() - i);
                Card temp = unknownCards.get(i);
                unknownCards.set(i, unknownCards.get(pick));
                unknownCards.set(pick, temp);
            }

            List<Card> fullBoard = new ArrayList<>(board);
            int next = opponents * 2;
            while (fullBoard.size() < BOARD_SIZE) {
                fullBoard.add(unknownCards.get(next));
                next++;
            }

            HandValue myValue = evaluator.evaluate(withBoard(holeCards, fullBoard));
            boolean lost = false;
            int tiedOpponents = 0;
            for (int o = 0; o < opponents && !lost; o++) {
                List<Card> theirCards = new ArrayList<>();
                theirCards.add(unknownCards.get(o * 2));
                theirCards.add(unknownCards.get(o * 2 + 1));
                int result = myValue.compareTo(evaluator.evaluate(withBoard(theirCards, fullBoard)));
                if (result < 0) {
                    lost = true;
                } else if (result == 0) {
                    tiedOpponents++;
                }
            }
            if (!lost) {
                wins = wins + 1.0 / (tiedOpponents + 1);
            }
        }
        return wins / trials;
    }

    private List<Card> buildUnknownCards(List<Card> holeCards, List<Card> board) {
        List<Card> unknownCards = new ArrayList<>();
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                Card card = new Card(rank, suit);
                if (!holeCards.contains(card) && !board.contains(card)) {
                    unknownCards.add(card);
                }
            }
        }
        return unknownCards;
    }

    private List<Card> withBoard(List<Card> holeCards, List<Card> board) {
        List<Card> cards = new ArrayList<>(holeCards);
        cards.addAll(board);
        return cards;
    }
}
