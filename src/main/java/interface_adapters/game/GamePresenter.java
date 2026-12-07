package interface_adapters.game;

import interface_adapters.ViewManagerModel;
import interface_adapters.settings.SettingsViewModel;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import use_case.GameStateOutputData;
import use_case.GameStateOutputData.BotTurn;
import use_case.player_action.PlayerActionOutputBoundary;
import use_case.player_action.PlayerActionOutputData;
import use_case.start_hand.StartHandOutputBoundary;
import use_case.start_hand.StartHandOutputData;

/**
 * Takes the game state from the start hand and player action use cases and puts it
 * into the GameViewModel so the game screen can draw it. It only formats data:
 * all the poker rules live in the use cases.
 */
public class GamePresenter implements StartHandOutputBoundary, PlayerActionOutputBoundary {

    private static final String NO_CARD = "/cards/null_card.png";
    private static final int[] DENOMINATIONS = {1, 5, 25, 50, 100};
    // How many of each of the four smaller chips to keep, so small bets can be made.
    private static final int[] SMALL_CHIP_COUNTS = {10, 5, 5, 4};
    private static final int BOT_TURN_DELAY_MS = 3000;
    private static final int FOLDED_BOT_TURN_DELAY_MS = 250;
    private static final int BOT_ACTION_DISPLAY_MS = 600;

    private Timer botTurnTimer;

    private final GameViewModel gameViewModel;
    private final SettingsViewModel settingsViewModel;
    private final ViewManagerModel viewManagerModel;
    private final int botTurnDelayMs;

    // Seat on the screen for each player name: 0 is the human, 1 and up are the opponents.
    private final Map<String, Integer> seatByName = new HashMap<>();

    /**
     * Creates a presenter that waits the usual time between bot moves.
     *
     * @param gameViewModel the game screen's view model
     * @param settingsViewModel the settings, used for the player's name
     * @param viewManagerModel switches between screens
     */
    public GamePresenter(GameViewModel gameViewModel, SettingsViewModel settingsViewModel,
                         ViewManagerModel viewManagerModel) {
        this(gameViewModel, settingsViewModel, viewManagerModel, BOT_TURN_DELAY_MS);
    }

    /**
     * Creates a presenter.
     *
     * @param gameViewModel the game screen's view model
     * @param settingsViewModel the settings, used for the player's name
     * @param viewManagerModel switches between screens
     * @param botTurnDelayMs milliseconds to wait between bot moves on screen
     */
    public GamePresenter(GameViewModel gameViewModel, SettingsViewModel settingsViewModel,
                         ViewManagerModel viewManagerModel, int botTurnDelayMs) {
        this.gameViewModel = gameViewModel;
        this.settingsViewModel = settingsViewModel;
        this.viewManagerModel = viewManagerModel;
        this.botTurnDelayMs = botTurnDelayMs;
    }

    /**
     * A new hand was dealt: draw the new cards, then let the human act.
     */
    @Override
    public void prepareSuccessView(final StartHandOutputData outputData) {
        runOnSwingThread(new Runnable() {
            @Override
            public void run() {
                if ("starting".equals(gameViewModel.getTurnState())) {
                    seatByName.clear();
                }
                playBotTurns(outputData, true);
            }
        });
    }

    /**
     * The human's move (and any bot moves after it) were applied.
     */
    @Override
    public void prepareSuccessView(final PlayerActionOutputData outputData) {
        runOnSwingThread(new Runnable() {
            @Override
            public void run() {
                gameViewModel.applyRaiseSelection();
                playBotTurns(outputData, false);
            }
        });
    }

    /**
     * Shows why the move or new hand was not allowed, and lets the human try again.
     */
    @Override
    public void prepareFailView(final String errorMessage) {
        runOnSwingThread(new Runnable() {
            @Override
            public void run() {
                String state = gameViewModel.getTurnState();
                gameViewModel.setTurnState("none");
                gameViewModel.setTurnState("starting".equals(state) ? "startFailed" : state);
                gameViewModel.setMessage(errorMessage);
            }
        });
    }

    /**
     * The use cases may run on a background thread, but Swing must only be updated on
     * its own thread. Runs the update there and waits for it to finish.
     */
    private void runOnSwingThread(Runnable update) {
        if (SwingUtilities.isEventDispatchThread()) {
            update.run();
            return;
        }
        try {
            SwingUtilities.invokeAndWait(update);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        }
    }

    /**
     * Converts card text from the use cases, like "As" or "Td", into the image
     * path used by the card labels, like "/cards/card_spades_14.png".
     *
     * @param card a rank symbol followed by a suit symbol
     * @return the path of that card's image
     */
    public static String cardImagePath(String card) {
        char rank = card.charAt(0);
        int value;
        if (rank == 'T') {
            value = 10;
        } else if (rank == 'J') {
            value = 11;
        } else if (rank == 'Q') {
            value = 12;
        } else if (rank == 'K') {
            value = 13;
        } else if (rank == 'A') {
            value = 14;
        } else {
            value = rank - '0';
        }

        char suit = card.charAt(1);
        String suitName;
        if (suit == 's') {
            suitName = "spades";
        } else if (suit == 'h') {
            suitName = "hearts";
        } else if (suit == 'd') {
            suitName = "diamonds";
        } else {
            suitName = "clubs";
        }

        String number = Integer.toString(value);
        if (value < 10) {
            number = "0" + number;
        }
        return "/cards/card_" + suitName + "_" + number + ".png";
    }

    private void playBotTurns(GameStateOutputData result, boolean newDeal) {
        if (botTurnTimer != null) {
            botTurnTimer.stop();
            botTurnTimer = null;
        }

        Iterator<BotTurn> turns = result.getBotTurns().iterator();
        if (!newDeal && botTurnDelayMs > 0 && !turns.hasNext() && result.isHandOver()
                && result.getWinnerNames().size() == 1 && result.getAmountWon() > gameViewModel.getPot()) {
            // A final call can trigger payout before the presenter receives another table snapshot.
            gameViewModel.setTurnState("none");
            gameViewModel.setPot(result.getAmountWon());
            schedulePlayback(BOT_ACTION_DISPLAY_MS, () -> {
                showTable(result);
                showTurnAndMessage(result);
            });
            return;
        }
        if (botTurnDelayMs == 0 || !turns.hasNext()) {
            showTable(result);
            if (newDeal) {
                gameViewModel.beginDealing();
            }
            showTurnAndMessage(result);
            return;
        }

        gameViewModel.setTurnState("none");
        gameViewModel.setMessage("");
        showNextBotTurn(turns, result, newDeal);
    }

    private void showNextBotTurn(Iterator<BotTurn> turns, GameStateOutputData result,
                                 boolean newDeal) {
        if (!turns.hasNext()) {
            showTable(result);
            showTurnAndMessage(result);
            return;
        }

        BotTurn turn = turns.next();
        GameStateOutputData before = turn.getBefore();
        showTable(before, before.getCurrentPlayerName());
        if (newDeal) {
            gameViewModel.beginDealing();
        }

        int thinkingDelay = before.getPlayerFolded().get(0)
                ? Math.min(botTurnDelayMs, FOLDED_BOT_TURN_DELAY_MS) : botTurnDelayMs;
        schedulePlayback(thinkingDelay, () -> {
            showTable(turn.getAfter());
            schedulePlayback(Math.min(BOT_ACTION_DISPLAY_MS, botTurnDelayMs),
                    () -> showNextBotTurn(turns, result, false));
        });
    }

    private void schedulePlayback(int delay, Runnable update) {
        botTurnTimer = new Timer(delay, event -> {
            botTurnTimer = null;
            update.run();
        });
        botTurnTimer.setRepeats(false);
        botTurnTimer.start();
    }

    private void showTable(GameStateOutputData data) {
        showTable(data, "");
    }

    private void showTable(GameStateOutputData data, String thinkingBot) {
        List<String> names = data.getPlayerNames();
        for (int i = 0; i < names.size(); i++) {
            if (!seatByName.containsKey(names.get(i))) {
                seatByName.put(names.get(i), i);
            }
        }

        int dealerIndex = names.indexOf(data.getDealerName());
        // The snapshot lists players still in the game in table order.
        int smallBlindIndex = names.size() == 2 ? dealerIndex : (dealerIndex + 1) % names.size();
        int bigBlindIndex = (smallBlindIndex + 1) % names.size();
        gameViewModel.setBlindSeats(
                seatOf(data, data.getDealerName()),
                seatOf(data, names.get(smallBlindIndex)),
                seatOf(data, names.get(bigBlindIndex)));
        int currentBets = data.getPlayerBets().stream().mapToInt(Integer::intValue).sum();
        gameViewModel.setPot(data.getPot() + currentBets);
        showHumanPlayer(data);
        showOpponents(data, thinkingBot);
        showCommunityCards(data.getCommunityCards());
    }

    private void showHumanPlayer(GameStateOutputData data) {
        String[] cards = data.getPlayerCards().get(0).split(" ");
        String status = "revealed";
        if (data.getPlayerFolded().get(0)) {
            status = "folded";
        }
        gameViewModel.setPlayerCards(cardImagePath(cards[0]), cardImagePath(cards[1]), status);

        int chips = data.getPlayerChips().get(0);
        int previousBalance = gameViewModel.getChipsHeld();
        if (chips < previousBalance) {
            gameViewModel.setPlayerChips(chips, spendChips(previousBalance, chips));
        } else if (chips > previousBalance) {
            gameViewModel.setPlayerChips(chips, splitIntoChips(chips));
        }
        gameViewModel.setPlayerCurrentBet(data.getPlayerBets().get(0));
    }

    private void showOpponents(GameStateOutputData data, String thinkingBot) {
        // Opponents who ran out of chips are no longer in the game; show them as empty seats.
        boolean[] stillPlaying = new boolean[gameViewModel.getPlayers()];
        List<String> names = data.getPlayerNames();

        for (int i = 1; i < names.size(); i++) {
            int seat = seatOf(data, names.get(i));
            stillPlaying[seat] = true;
            int opponent = seat - 1;

            String cardText = data.getPlayerCards().get(i);
            if (data.getPlayerFolded().get(i)) {
                gameViewModel.setOpponentCards(opponent, NO_CARD, NO_CARD, "folded");
            } else if (cardText.equals(GameStateOutputData.HIDDEN_CARDS)) {
                gameViewModel.setOpponentCards(opponent, NO_CARD, NO_CARD, "hidden");
            } else {
                String[] cards = cardText.split(" ");
                gameViewModel.setOpponentCards(opponent, cardImagePath(cards[0]),
                        cardImagePath(cards[1]), "revealed");
            }
            gameViewModel.setOpponentChips(opponent, data.getPlayerChips().get(i));
            String botName = names.get(i);
            String action;
            if (data.getPlayerFolded().get(i)) {
                action = "Folded";
            } else if (botName.equals(thinkingBot)) {
                action = "Thinking...";
            } else {
                action = latestBotAction(data.getActionLog(), botName);
            }
            gameViewModel.setOpponentAction(opponent, action);
        }

        for (int seat = 1; seat < stillPlaying.length; seat++) {
            if (!stillPlaying[seat]) {
                gameViewModel.setOpponentCards(seat - 1, NO_CARD, NO_CARD, "");
                gameViewModel.setOpponentChips(seat - 1, 0);
                gameViewModel.setOpponentAction(seat - 1, "");
            }
        }
    }

    private String latestBotAction(List<String> log, String botName) {
        String prefix = botName + " ";
        for (int i = log.size() - 1; i >= 0; i--) {
            String entry = log.get(i);
            if (!entry.startsWith(prefix)) {
                continue;
            }
            String action = entry.substring(prefix.length());
            if (action.equals("checks")) {
                return "Checked";
            }
            if (action.startsWith("calls ")) {
                return "Called $" + action.substring("calls ".length());
            }
            if (action.startsWith("raises to ")) {
                return "Raises $" + action.substring("raises to ".length());
            }
            if (action.startsWith("posts small blind ")) {
                return "Posts small blind ($" + action.substring("posts small blind ".length()) + ")";
            }
            if (action.startsWith("posts big blind ")) {
                return "Posts big blind ($" + action.substring("posts big blind ".length()) + ")";
            }
        }
        return "";
    }

    /**
     * Before the flop all five cards are face down; then the flop, turn and river
     * are turned over as they are dealt.
     */
    private void showCommunityCards(List<String> cards) {
        if (cards.size() < 3) {
            List<String> faceDown = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                faceDown.add(NO_CARD);
            }
            gameViewModel.setCommunityCardsHidden(faceDown);
            return;
        }
        gameViewModel.setFlop(cardImagePath(cards.get(0)), cardImagePath(cards.get(1)),
                cardImagePath(cards.get(2)));
        if (cards.size() >= 4) {
            gameViewModel.setTurn(cardImagePath(cards.get(3)));
        }
        if (cards.size() >= 5) {
            gameViewModel.setRiver(cardImagePath(cards.get(4)));
        }
    }

    private void showTurnAndMessage(GameStateOutputData data) {
        // Go through "none" first so the buttons and chip selector always refresh.
        gameViewModel.setTurnState("none");
        gameViewModel.setCallAmount(data.getAmountToCall());

        if (data.isHandOver()) {
            gameViewModel.setMessage(handResultText(data));
            gameViewModel.setTurnState("handOver");
            return;
        }

        gameViewModel.setMessage("");
        if (data.isHumanTurn()) {
            // The chip selector counts chips being added, not the total bet.
            int humanBet = data.getPlayerBets().get(0);
            gameViewModel.setCurrentBetToMatch(data.getMinimumRaiseTo() - humanBet);
            if (data.getAmountToCall() > 0) {
                gameViewModel.setTurnState("facingBet");
            } else {
                gameViewModel.setTurnState("unopened");
            }
        }
    }

    private String handResultText(GameStateOutputData data) {
        List<String> winners = data.getWinnerNames();
        String names = "";
        for (int i = 0; i < winners.size(); i++) {
            if (i > 0) {
                names = names + " and ";
            }
            names = names + displayName(data, winners.get(i));
        }

        String text;
        if (winners.size() == 1) {
            text = names + " wins $" + data.getAmountWon();
        } else {
            text = names + " split the pot, $" + data.getAmountWon() + " each";
        }
        if (!data.getWinningHand().isEmpty()) {
            text = text + " with " + data.getWinningHand().toLowerCase().replace('_', ' ');
        }
        return text;
    }

    private String displayName(GameStateOutputData data, String name) {
        int seat = seatOf(data, name);
        if (seat == 0) {
            return name;
        }
        Map<String, String> info = gameViewModel.players.get("player" + (seat - 1));
        if (info == null) {
            return name;
        }
        return info.get("Name");
    }

    private int seatOf(GameStateOutputData data, String name) {
        Integer seat = seatByName.get(name);
        if (seat == null) {
            return data.getPlayerNames().indexOf(name);
        }
        return seat;
    }

    private Map<Integer, Integer> spendChips(int previousBalance, int balance) {
        List<Integer> values = gameViewModel.getChipValues();
        int smallest = values.get(0);
        int remaining = (previousBalance / smallest - balance / smallest) * smallest;
        Map<Integer, Integer> chips = new HashMap<>(gameViewModel.chips);

        for (int i = DENOMINATIONS.length - 1; i >= 0; i--) {
            int denomination = DENOMINATIONS[i];
            int count = chips.getOrDefault(denomination, 0);
            int spent = Math.min(count, remaining / values.get(i));
            chips.put(denomination, count - spent);
            remaining -= spent * values.get(i);
        }
        if (remaining == 0) {
            return chips;
        }

        // Exact change is unavailable. Break the smallest chip still in the stack.
        for (int i = 0; i < DENOMINATIONS.length; i++) {
            int denomination = DENOMINATIONS[i];
            int count = chips.get(denomination);
            if (count > 0) {
                chips.put(denomination, count - 1);
                splitIntoChips(values.get(i) - remaining)
                        .forEach((key, change) -> chips.merge(key, change, Integer::sum));
                return chips;
            }
        }
        return splitIntoChips(balance);
    }

    /**
     * Splits a chip total into chip counts for the chip display and the raise selector.
     * A few of each smaller chip are kept so the player can still make small bets.
     */
    private Map<Integer, Integer> splitIntoChips(int total) {
        List<Integer> values = gameViewModel.getChipValues();
        int[] counts = new int[DENOMINATIONS.length];
        int remaining = total;

        for (int i = 0; i < SMALL_CHIP_COUNTS.length; i++) {
            int take = Math.min(SMALL_CHIP_COUNTS[i], remaining / values.get(i));
            counts[i] = take;
            remaining = remaining - take * values.get(i);
        }
        for (int i = DENOMINATIONS.length - 1; i >= 0; i--) {
            int take = remaining / values.get(i);
            counts[i] = counts[i] + take;
            remaining = remaining - take * values.get(i);
        }

        Map<Integer, Integer> chips = new HashMap<>();
        for (int i = 0; i < DENOMINATIONS.length; i++) {
            chips.put(DENOMINATIONS[i], counts[i]);
        }
        return chips;
    }
}
