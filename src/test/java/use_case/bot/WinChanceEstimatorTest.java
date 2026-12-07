package use_case.bot;

import entity.Card;
import entity.Rank;
import entity.Suit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WinChanceEstimatorTest {

    private final WinChanceEstimator estimator = new WinChanceEstimator(new Random(7));

    @Test
    void quadAcesAlmostAlwaysWin() {
        List<Card> hole = Arrays.asList(new Card(Rank.ACE, Suit.SPADES), new Card(Rank.ACE, Suit.HEARTS));
        List<Card> board = Arrays.asList(new Card(Rank.ACE, Suit.CLUBS), new Card(Rank.ACE, Suit.DIAMONDS),
                new Card(Rank.SEVEN, Suit.HEARTS));
        assertTrue(estimator.estimate(hole, board, 3) > 0.95);
    }

    @Test
    void sevenTwoOffsuitIsWeakPreFlop() {
        List<Card> hole = Arrays.asList(new Card(Rank.SEVEN, Suit.SPADES), new Card(Rank.TWO, Suit.HEARTS));
        double chance = estimator.estimate(hole, new ArrayList<Card>(), 3);
        assertTrue(chance < 0.2, "7-2 offsuit against 3 players was " + chance);
    }

    @Test
    void pocketAcesBeatOneOpponentMostOfTheTime() {
        List<Card> hole = Arrays.asList(new Card(Rank.ACE, Suit.SPADES), new Card(Rank.ACE, Suit.HEARTS));
        double chance = estimator.estimate(hole, new ArrayList<Card>(), 1);
        assertTrue(chance > 0.75 && chance < 0.92, "aces heads up was " + chance);
    }

    @Test
    void unbeatableBoardIsAlwaysASplit() {
        // A royal flush on the board: everyone ties, so a heads-up hand gets half.
        List<Card> hole = Arrays.asList(new Card(Rank.TWO, Suit.CLUBS), new Card(Rank.THREE, Suit.CLUBS));
        List<Card> board = Arrays.asList(new Card(Rank.ACE, Suit.SPADES), new Card(Rank.KING, Suit.SPADES),
                new Card(Rank.QUEEN, Suit.SPADES), new Card(Rank.JACK, Suit.SPADES),
                new Card(Rank.TEN, Suit.SPADES));
        assertEquals(0.5, estimator.estimate(hole, board, 1), 0.0001);
    }
}
