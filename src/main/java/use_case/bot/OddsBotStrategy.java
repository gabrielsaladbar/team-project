package use_case.bot;

import entity.ActionType;
import entity.BotDecision;
import entity.BotPersonality;
import entity.BotStrategy;
import entity.Card;
import entity.Game;
import entity.HandCategory;
import entity.HandEvaluator;
import entity.Player;
import use_case.hand_odds.HandOddsGateway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A bot that decides using its chance of winning. The chance comes from the odds API
 * (through HandOddsGateway), or from a local simulation if the API cannot be used.
 * It folds when the price is too high for its chance, calls when it is worth it, and
 * raises an amount that grows with its chance and the size of the pot.
 */
public class OddsBotStrategy implements BotStrategy {

    // Raises allowed in one betting round before bots only call or fold.
    private static final int MAX_RAISES_PER_ROUND = 3;

    // Win chance needed to raise, and the raise size as a fraction of the pot.
    private static final double MONSTER_CHANCE = 0.85;
    private static final double MONSTER_POT_FRACTION = 1.2;
    private static final double STRONG_CHANCE = 0.70;
    private static final double STRONG_POT_FRACTION = 0.75;
    private static final double GOOD_CHANCE = 0.55;
    private static final double GOOD_POT_FRACTION = 0.5;

    // Win chance needed before a bot will shove all its chips in with a raise.
    private static final double RAISE_ALL_IN_CHANCE = 0.9;
    // Win chance needed to call off all its chips, unless the call is small next to the pot.
    private static final double CALL_ALL_IN_CHANCE = 0.75;
    // An all-in call is "small" if it is at most this fraction of the pot.
    private static final double SMALL_CALL_POT_FRACTION = 0.25;
    // A call is a big risk if it costs more than this fraction of the bot's chips.
    private static final double BIG_RISK_STACK_FRACTION = 0.5;
    // Quads or better is treated as at least this strong, whatever the odds say.
    private static final double MADE_MONSTER_CHANCE = 0.95;

    // How much the win chance must beat the pot odds by to call.
    private static final double CAUTIOUS_MARGIN = 0.08;
    private static final double BALANCED_MARGIN = 0.04;
    private static final double AGGRESSIVE_MARGIN = 0.01;

    // Raise sizes are multiplied by this for each personality.
    private static final double CAUTIOUS_SIZE = 0.75;
    private static final double BALANCED_SIZE = 1.0;
    private static final double AGGRESSIVE_SIZE = 1.25;

    // Win chance needed to make a call that costs more than half the bot's chips.
    private static final double CAUTIOUS_BIG_RISK_CHANCE = 0.7;
    private static final double BALANCED_BIG_RISK_CHANCE = 0.6;
    private static final double AGGRESSIVE_BIG_RISK_CHANCE = 0.55;

    // Chance of betting half the pot as a bluff when checking would be free.
    private static final double CAUTIOUS_BLUFF = 0.0;
    private static final double BALANCED_BLUFF = 0.05;
    private static final double AGGRESSIVE_BLUFF = 0.12;
    // Chance an aggressive bot calls a small bet it should fold.
    private static final double AGGRESSIVE_BLUFF_CALL = 0.05;
    // A bluff call is only made if it costs at most this fraction of the bot's chips.
    private static final double BLUFF_CALL_STACK_FRACTION = 0.25;

    // Clear the saved win chances now and then so the map does not keep growing.
    private static final int MAX_SAVED_CHANCES = 100;

    private final HandOddsGateway oddsGateway;
    private final WinChanceEstimator estimator;
    private final Random random;
    private final HandEvaluator evaluator = new HandEvaluator();
    private final Map<String, Double> savedChances = new HashMap<>();
    private boolean toldUserApi = false;
    private boolean toldUserFallback = false;

    /**
     * Creates the strategy.
     *
     * @param oddsGateway asks the odds API for a win chance
     * @param estimator used when the API fails or has no key
     * @param random used for bluffs; pass a seeded Random in tests
     */
    public OddsBotStrategy(HandOddsGateway oddsGateway, WinChanceEstimator estimator, Random random) {
        this.oddsGateway = oddsGateway;
        this.estimator = estimator;
        this.random = random;
    }

    /**
     * Chooses fold, check, call or raise for the bot, and how much to raise to.
     *
     * @param game the current game
     * @param bot the bot whose turn it is
     * @return a legal decision
     */
    @Override
    public BotDecision decide(Game game, Player bot) {
        BotPersonality personality = bot.getPersonality();
        if (personality == null) {
            personality = BotPersonality.BALANCED;
        }

        double winChance = getWinChance(game, bot);
        int toCall = Math.min(game.getAmountToCall(bot), bot.getChips());
        int pot = totalPot(game);

        int raiseTo = chooseRaiseTo(game, bot, personality, winChance, pot);
        if (raiseTo > 0) {
            return new BotDecision(ActionType.RAISE, raiseTo);
        }
        if (toCall == 0) {
            return new BotDecision(ActionType.CHECK, 0);
        }
        if (shouldCall(bot, personality, winChance, toCall, pot)) {
            return new BotDecision(ActionType.CALL, 0);
        }
        return new BotDecision(ActionType.FOLD, 0);
    }

    /**
     * Returns the total to raise to, or 0 if the bot should not raise.
     */
    private int chooseRaiseTo(Game game, Player bot, BotPersonality personality,
                              double winChance, int pot) {
        int maxRaiseTo = bot.getChips() + bot.getCurrentBet();
        if (game.getStreetAggressions() >= MAX_RAISES_PER_ROUND
                || maxRaiseTo < game.getMinimumRaiseTo()) {
            return 0;
        }

        double potFraction;
        if (winChance >= MONSTER_CHANCE) {
            potFraction = MONSTER_POT_FRACTION;
        } else if (winChance >= STRONG_CHANCE) {
            potFraction = STRONG_POT_FRACTION;
        } else if (winChance >= GOOD_CHANCE) {
            potFraction = GOOD_POT_FRACTION;
        } else if (game.getAmountToCall(bot) == 0 && random.nextDouble() < bluffChance(personality)) {
            potFraction = GOOD_POT_FRACTION;
        } else {
            return 0;
        }

        int toCall = game.getAmountToCall(bot);
        int raiseBy = (int) (potFraction * sizeFactor(personality) * (pot + toCall));
        int raiseTo = game.getCurrentHighestBet() + roundToSmallBlind(game, raiseBy);
        if (winChance >= RAISE_ALL_IN_CHANCE && raiseTo * 2 >= maxRaiseTo) {
            // Very strong and already betting half the stack: put it all in.
            raiseTo = maxRaiseTo;
        }
        raiseTo = Math.max(raiseTo, game.getMinimumRaiseTo());
        raiseTo = Math.min(raiseTo, maxRaiseTo);

        // Do not risk most of the stack on a raise unless the hand is good enough to call that much.
        int cost = raiseTo - bot.getCurrentBet();
        if (cost > bot.getChips() * BIG_RISK_STACK_FRACTION && winChance < bigRiskChance(personality)) {
            return 0;
        }
        if (raiseTo == maxRaiseTo && winChance < CALL_ALL_IN_CHANCE) {
            return 0;
        }
        return raiseTo;
    }

    private boolean shouldCall(Player bot, BotPersonality personality, double winChance,
                               int toCall, int pot) {
        double potOdds = (double) toCall / (pot + toCall);
        if (winChance < potOdds + margin(personality)) {
            boolean smallCall = toCall <= bot.getChips() * BLUFF_CALL_STACK_FRACTION;
            return personality == BotPersonality.AGGRESSIVE && smallCall
                    && random.nextDouble() < AGGRESSIVE_BLUFF_CALL;
        }

        boolean allIn = toCall >= bot.getChips();
        if (allIn) {
            boolean smallNextToPot = toCall <= pot * SMALL_CALL_POT_FRACTION;
            return smallNextToPot || winChance >= CALL_ALL_IN_CHANCE;
        }
        if (toCall > bot.getChips() * BIG_RISK_STACK_FRACTION) {
            return winChance >= bigRiskChance(personality);
        }
        return true;
    }

    /**
     * Gets the bot's chance of winning, asking the API at most once per bot per stage.
     */
    private double getWinChance(Game game, Player bot) {
        String holeCards = cardsToText(bot.getHoleCards());
        String board = cardsToText(game.getCommunityCards());
        String key = bot.getName() + "|" + game.getStage() + "|" + holeCards + "|" + board;
        Double saved = savedChances.get(key);
        if (saved != null) {
            return saved;
        }

        int opponents = countOpponentsInHand(game, bot);
        double chance;
        try {
            chance = oddsGateway.getWinProbability(holeCards, board, opponents);
            if (chance < 0 || chance > 1) {
                throw new IllegalStateException("Win chance out of range: " + chance);
            }
            if (!toldUserApi) {
                System.out.println("Bots are using the Oanor odds API for win chances.");
                toldUserApi = true;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            chance = estimateLocally(game, bot, opponents, e);
        } catch (Exception e) {
            chance = estimateLocally(game, bot, opponents, e);
        }

        if (madeHandIsQuadsOrBetter(game, bot)) {
            chance = Math.max(chance, MADE_MONSTER_CHANCE);
        }
        if (savedChances.size() >= MAX_SAVED_CHANCES) {
            savedChances.clear();
        }
        savedChances.put(key, chance);
        return chance;
    }

    private double estimateLocally(Game game, Player bot, int opponents, Exception reason) {
        if (!toldUserFallback) {
            System.out.println("Bots are using the local win chance estimate ("
                    + reason.getMessage() + ").");
            toldUserFallback = true;
        }
        return estimator.estimate(bot.getHoleCards(), game.getCommunityCards(), opponents);
    }

    private boolean madeHandIsQuadsOrBetter(Game game, Player bot) {
        if (game.getCommunityCards().size() < 3) {
            return false;
        }
        List<Card> cards = new ArrayList<>(bot.getHoleCards());
        cards.addAll(game.getCommunityCards());
        return evaluator.evaluate(cards).getCategory().compareTo(HandCategory.FOUR_OF_A_KIND) >= 0;
    }

    private int countOpponentsInHand(Game game, Player bot) {
        int count = 0;
        for (Player player : game.getPlayers()) {
            if (player != bot && !player.isFolded()) {
                count++;
            }
        }
        return Math.max(1, Math.min(5, count));
    }

    /**
     * The pot plus everything bet so far this round.
     */
    private int totalPot(Game game) {
        int total = game.getPot();
        for (Player player : game.getPlayers()) {
            total = total + player.getCurrentBet();
        }
        return total;
    }

    private int roundToSmallBlind(Game game, int amount) {
        int unit = Math.max(1, game.getSmallBlind());
        return (amount / unit) * unit;
    }

    private String cardsToText(List<Card> cards) {
        String text = "";
        for (Card card : cards) {
            text = text + card.toString();
        }
        return text;
    }

    private double margin(BotPersonality personality) {
        if (personality == BotPersonality.CAUTIOUS) {
            return CAUTIOUS_MARGIN;
        }
        if (personality == BotPersonality.AGGRESSIVE) {
            return AGGRESSIVE_MARGIN;
        }
        return BALANCED_MARGIN;
    }

    private double sizeFactor(BotPersonality personality) {
        if (personality == BotPersonality.CAUTIOUS) {
            return CAUTIOUS_SIZE;
        }
        if (personality == BotPersonality.AGGRESSIVE) {
            return AGGRESSIVE_SIZE;
        }
        return BALANCED_SIZE;
    }

    private double bigRiskChance(BotPersonality personality) {
        if (personality == BotPersonality.CAUTIOUS) {
            return CAUTIOUS_BIG_RISK_CHANCE;
        }
        if (personality == BotPersonality.AGGRESSIVE) {
            return AGGRESSIVE_BIG_RISK_CHANCE;
        }
        return BALANCED_BIG_RISK_CHANCE;
    }

    private double bluffChance(BotPersonality personality) {
        if (personality == BotPersonality.CAUTIOUS) {
            return CAUTIOUS_BLUFF;
        }
        if (personality == BotPersonality.AGGRESSIVE) {
            return AGGRESSIVE_BLUFF;
        }
        return BALANCED_BLUFF;
    }
}
