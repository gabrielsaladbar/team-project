package use_case.bot;

import data_access.InMemoryGameDataAccessObject;
import entity.ActionType;
import entity.BotDecision;
import entity.BotPersonality;
import entity.BotStrategy;
import entity.Card;
import entity.Game;
import entity.Player;
import entity.Rank;
import entity.Stage;
import entity.Suit;
import org.junit.jupiter.api.Test;
import use_case.HandManager;
import use_case.hand_odds.HandOddsGateway;
import use_case.player_action.FakePlayerActionPresenter;
import use_case.player_action.PlayerActionInputData;
import use_case.player_action.PlayerActionInteractor;
import use_case.start_hand.FakeStartHandPresenter;
import use_case.start_hand.StartHandInputData;
import use_case.start_hand.StartHandInteractor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OddsBotStrategyTest {

    /** Always answers with the same win chance and counts how often it is asked. */
    private static class FixedOddsGateway implements HandOddsGateway {
        private final double chance;
        private int calls = 0;

        FixedOddsGateway(double chance) {
            this.chance = chance;
        }

        @Override
        public double getWinProbability(String holeCards, String board, int opponents) {
            calls++;
            return chance;
        }
    }

    /** Acts like the API with no key set. */
    private static class FailingOddsGateway implements HandOddsGateway {
        @Override
        public double getWinProbability(String holeCards, String board, int opponents)
                throws IOException {
            throw new IOException("Set OANOR_API_KEY before requesting odds.");
        }
    }

    /** Never bluffs, so tests get the same answer every time. */
    private static class NoBluffRandom extends Random {
        @Override
        public double nextDouble() {
            return 0.99;
        }
    }

    private final Player alice = new Player("Alice", 5000, false);
    private Player bot;
    private Game game;

    /**
     * Sets up a game before the flop where Alice has bet aliceBet into a pot of pot,
     * and it is the bot's turn with botChips chips.
     */
    private void setUp(int pot, int aliceBet, int botChips) {
        bot = new Player("Bot 1", botChips, BotPersonality.BALANCED);
        alice.receiveCards(new Card(Rank.TWO, Suit.CLUBS), new Card(Rank.THREE, Suit.CLUBS));
        bot.receiveCards(new Card(Rank.ACE, Suit.SPADES), new Card(Rank.KING, Suit.SPADES));
        List<Player> players = new ArrayList<>();
        players.add(alice);
        players.add(bot);
        game = new Game(players, 10, 20);
        game.setStage(Stage.PRE_FLOP);
        game.addToPot(pot);
        alice.bet(aliceBet);
        game.setCurrentHighestBet(aliceBet);
        game.setCurrentPlayerIndex(1);
    }

    private OddsBotStrategy strategy(HandOddsGateway gateway) {
        return new OddsBotStrategy(gateway, new WinChanceEstimator(new Random(1), 100), new NoBluffRandom());
    }

    private BotDecision decide(double chance) {
        return strategy(new FixedOddsGateway(chance)).decide(game, bot);
    }

    private void assertLegal(BotDecision decision) {
        HandManager rules = new HandManager(strategy(new FailingOddsGateway()));
        assertNull(rules.getIllegalMoveMessage(game, bot, decision.getType(), decision.getAmount()));
    }

    @Test
    void veryStrongHandRaisesAtLeastHalfThePot() {
        setUp(100, 0, 1000);
        BotDecision decision = decide(0.95);

        assertEquals(ActionType.RAISE, decision.getType());
        assertTrue(decision.getAmount() >= 50 + game.getMinimumRaiseTo(),
                "raised to " + decision.getAmount());
        assertLegal(decision);
    }

    @Test
    void weakHandFoldsToABigBet() {
        setUp(100, 300, 1000);
        assertEquals(ActionType.FOLD, decide(0.2).getType());
    }

    @Test
    void weakHandChecksWhenCheckingIsFree() {
        setUp(100, 0, 1000);
        assertEquals(ActionType.CHECK, decide(0.2).getType());
    }

    @Test
    void callForMoreThanHalfTheStackNeedsAGoodHand() {
        // Calling 600 of 610 chips: the pot odds are fine, but it risks almost everything.
        setUp(1000, 600, 610);
        assertEquals(ActionType.FOLD, decide(0.45).getType());
        assertEquals(ActionType.CALL, decide(0.8).getType());
    }

    @Test
    void allInCallOnlyWithAHighChance() {
        // Alice bets 800 and the bot only has 500, so calling puts the bot all in.
        setUp(400, 800, 500);
        assertEquals(ActionType.FOLD, decide(0.7).getType());
        assertEquals(ActionType.CALL, decide(0.8).getType());
    }

    @Test
    void allInRaiseOnlyWithAHighChance() {
        // A pot-sized raise would be more than the bot's 200 chips.
        setUp(1000, 0, 200);
        assertEquals(ActionType.CHECK, decide(0.7).getType());

        BotDecision decision = decide(0.95);
        assertEquals(ActionType.RAISE, decision.getType());
        assertEquals(200, decision.getAmount());
        assertLegal(decision);
    }

    @Test
    void gatewayFailureFallsBackToTheEstimate() {
        setUp(100, 300, 1000);
        BotDecision decision = strategy(new FailingOddsGateway()).decide(game, bot);
        assertLegal(decision);
    }

    @Test
    void gatewayIsAskedOncePerBotPerStage() {
        setUp(100, 0, 1000);
        FixedOddsGateway gateway = new FixedOddsGateway(0.5);
        OddsBotStrategy strategy = strategy(gateway);

        strategy.decide(game, bot);
        strategy.decide(game, bot);
        assertEquals(1, gateway.calls);

        game.addCommunityCard(new Card(Rank.FOUR, Suit.HEARTS));
        game.addCommunityCard(new Card(Rank.NINE, Suit.HEARTS));
        game.addCommunityCard(new Card(Rank.JACK, Suit.DIAMONDS));
        game.setStage(Stage.FLOP);
        strategy.decide(game, bot);
        strategy.decide(game, bot);
        assertEquals(2, gateway.calls);
    }

    @Test
    void noMoreRaisesAfterThreeThisRound() {
        setUp(100, 300, 2000);
        game.recordRaiseTo(100);
        game.recordRaiseTo(200);
        game.recordRaiseTo(300);
        assertEquals(ActionType.CALL, decide(0.95).getType());
    }

    @Test
    void quadsRaiseWellAboveTheMinimumEvenIfTheOddsSayOtherwise() {
        setUp(200, 0, 1000);
        game.addCommunityCard(new Card(Rank.ACE, Suit.HEARTS));
        game.addCommunityCard(new Card(Rank.ACE, Suit.CLUBS));
        game.addCommunityCard(new Card(Rank.ACE, Suit.DIAMONDS));
        game.setStage(Stage.FLOP);

        BotDecision decision = decide(0.4);
        assertEquals(ActionType.RAISE, decision.getType());
        assertTrue(decision.getAmount() >= 100 + game.getMinimumRaiseTo());
    }

    /** Wraps a strategy and remembers any decision the rules would not allow. */
    private static class RuleCheckingStrategy implements BotStrategy {
        private final BotStrategy inner;
        private final HandManager rules;
        private String problem = null;

        RuleCheckingStrategy(BotStrategy inner) {
            this.inner = inner;
            this.rules = new HandManager(inner);
        }

        @Override
        public BotDecision decide(Game game, Player player) {
            BotDecision decision = inner.decide(game, player);
            String message = rules.getIllegalMoveMessage(game, player, decision.getType(), decision.getAmount());
            if (message != null && problem == null) {
                problem = player.getName() + " " + decision.getType() + " " + decision.getAmount() + ": " + message;
            }
            return decision;
        }
    }

    @Test
    void fullHandsWithoutTheApiOnlyMakeLegalMoves() {
        for (int seed = 0; seed < 30; seed++) {
            InMemoryGameDataAccessObject dataAccess = new InMemoryGameDataAccessObject();
            RuleCheckingStrategy checked = new RuleCheckingStrategy(new OddsBotStrategy(
                    new FailingOddsGateway(), new WinChanceEstimator(new Random(seed), 50), new Random(seed)));
            new StartHandInteractor(dataAccess, new FakeStartHandPresenter(), checked, new Random(seed))
                    .execute(new StartHandInputData("Alice", 4, 300, 5, 10));
            FakePlayerActionPresenter presenter = new FakePlayerActionPresenter();
            PlayerActionInteractor interactor = new PlayerActionInteractor(dataAccess, presenter, checked);
            Game played = dataAccess.getCurrentGame();

            for (int moves = 0; moves < 50 && played.getStage() != Stage.HAND_OVER; moves++) {
                ActionType move = ActionType.CALL;
                if (played.getAmountToCall(played.getHumanPlayer()) == 0) {
                    move = ActionType.CHECK;
                }
                interactor.execute(new PlayerActionInputData(move, 0));
            }
            assertNull(checked.problem);
            assertEquals(Stage.HAND_OVER, played.getStage());
        }
    }
}
