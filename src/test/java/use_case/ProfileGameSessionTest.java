package use_case;

import data_access.FilePlayerProfileGateway;
import data_access.InMemoryGameDataAccessObject;
import entity.ActionType;
import entity.BotStrategy;
import entity.Card;
import entity.Game;
import entity.HandCategory;
import entity.PlayerProfile;
import entity.Rank;
import entity.Stage;
import entity.Suit;
import interface_adapters.game.GameController;
import interface_adapters.game.GamePresenter;
import interface_adapters.game.GameViewModel;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.player_action.FakePlayerActionPresenter;
import use_case.player_action.PlayerActionInputData;
import use_case.player_action.PlayerActionInteractor;
import use_case.start_hand.FakeStartHandPresenter;
import use_case.start_hand.StartHandInputData;
import use_case.start_hand.StartHandInteractor;
import use_case.view_stats.GameHistoryGateway.Outcome;
import view.swing_assets.PlayerChoicePanel;

import static org.junit.jupiter.api.Assertions.*;

class ProfileGameSessionTest {
    @TempDir Path directory;
    private final InMemoryGameDataAccessObject games = new InMemoryGameDataAccessObject();
    private final FakeStartHandPresenter deal = new FakeStartHandPresenter();
    private final List<String> errors = new ArrayList<>();
    private final StartHandInputData table = new StartHandInputData("Lobby default", 1, 1000, 10, 20);
    private FilePlayerProfileGateway files;
    private ProfileGameSession session;
    private String active = "alice-id";

    @BeforeEach
    void setUp() throws IOException {
        files = new FilePlayerProfileGateway(directory);
        files.openProfile(new PlayerProfile(active, "Alice", "alice.png", 650));
        session = sessionWithWriter(files::saveResult);
    }

    private ProfileGameSession sessionWithWriter(ProfileGameSession.HandResults writer) {
        return sessionWithBots(new CallingBotStrategy(), writer);
    }

    private ProfileGameSession sessionWithBots(BotStrategy bots, ProfileGameSession.HandResults writer) {
        return new ProfileGameSession(games, new StartHandInteractor(games, deal, bots, new Random(17)),
                new PlayerActionInteractor(games, new FakePlayerActionPresenter(), bots),
                () -> files.loadProfile(active), writer, errors::add);
    }

    private void act(ActionType action) {
        session.execute(new PlayerActionInputData(action, 0));
    }

    @Test
    void twoFoldsWriteDistinctHandsAndTheNextTableUsesTheSavedBalance() throws IOException {
        session.execute(table);
        Game game = games.getCurrentGame();
        assertEquals("Alice", game.getHumanPlayer().getName());
        assertEquals(640, game.getHumanPlayer().getChips());
        assertEquals(980, game.getPlayers().get(1).getChips());
        assertTrue(files.findRecentOutcomes(active, 10).isEmpty());
        String firstHand = game.getHandId();
        session.execute(new PlayerActionInputData(ActionType.CHECK, 0)); // Invalid while facing the blind.
        assertTrue(game.getHumanDecisions().isEmpty());
        act(ActionType.FOLD);
        assertEquals(640, files.loadProfile(active).getChips());
        act(ActionType.FOLD);
        assertEquals(List.of(Outcome.LOSS), files.findRecentOutcomes(active, 10));

        session.execute(StartHandInputData.nextHand());
        assertNotEquals(firstHand, game.getHandId());
        act(ActionType.FOLD);
        assertEquals(620, files.loadProfile(active).getChips());
        assertEquals(1, files.findRecentHands(active, 2).get(0).getDecisions().size());
        var first = files.findRecentHands(active, 2).get(1).getDecisions().get(0);
        assertEquals(ActionType.FOLD, first.action);
        assertEquals(640, first.stack);
        assertEquals(10, first.toCall);
        assertEquals(0, first.priorAggressions);
        assertEquals("", first.board);
        assertFalse(first.canThreeBet());
        assertEquals(-20, files.findRecentHands(active, 2).get(0).getNetChipChange());
        assertEquals(-10, files.findRecentHands(active, 2).get(1).getNetChipChange());
        assertEquals(List.of(Outcome.LOSS, Outcome.LOSS), files.findRecentOutcomes(active, 10));

        session.execute(table);
        assertEquals(610, games.getCurrentGame().getHumanPlayer().getChips());
    }

    @Test
    void aLegalPreflopReraiseIsCountedOnceInTheRealGame() throws IOException {
        session = sessionWithBots((game, bot) -> {
            if (game.getStage() == Stage.PRE_FLOP && game.getStreetAggressions() == 0) {
                return new entity.BotDecision(ActionType.RAISE, game.getMinimumRaiseTo());
            }
            return new entity.BotDecision(ActionType.FOLD, 0);
        }, files::saveResult);
        session.execute(table);
        act(ActionType.CALL); // Limp, then the big blind opens to 40.
        session.execute(new PlayerActionInputData(ActionType.RAISE, 80));
        var p = files.getPlayerPreferences(active);
        assertEquals(1, p.threeBetRate.count);
        assertEquals(1, p.threeBetRate.opportunities);
        assertEquals(1, p.facingRaiseSize(20, 20).rate(ActionType.RAISE).count);
        assertEquals(0, p.facingReraise().rate(ActionType.RAISE).opportunities);
    }

    @Test
    void botReraiseIsCapturedBeforeHumanFoldAndTheDecisionIsIsolatedByPlayer() throws IOException {
        session = sessionWithBots((game, bot) -> new entity.BotDecision(ActionType.RAISE,
                game.getMinimumRaiseTo()), files::saveResult);
        session.execute(table);
        session.execute(new PlayerActionInputData(ActionType.RAISE, 40));
        act(ActionType.FOLD);
        var decisions = files.findRecentHands(active, 1).get(0).getDecisions();
        assertEquals(2, decisions.size());
        var fold = decisions.get(1);
        assertEquals(2, fold.priorAggressions);
        assertEquals(610, fold.stack);
        assertEquals(20, fold.lastRaiseIncrement);
        assertEquals(20, fold.toCall);
        assertTrue(fold.facingReraise());
        assertFalse(fold.canThreeBet());
        assertEquals(1, files.getPlayerPreferences(active).facingReraise().rate(ActionType.FOLD).count);
        assertEquals(0, files.getPlayerPreferences("bob").facingReraise().rate(ActionType.FOLD).opportunities);
    }

    @Test
    void lastBotFoldsAndTheHumanKeepsThePot() throws IOException {
        session = sessionWithBots(new FoldingBotStrategy(), files::saveResult);
        session.execute(table);
        session.execute(new PlayerActionInputData(ActionType.RAISE, 40));
        assertEquals(List.of(Outcome.WIN), files.findRecentOutcomes(active, 10));
        assertEquals(670, files.loadProfile(active).getChips());
        assertEquals(40, files.findRecentHands(active, 1).get(0).getDecisions().get(0).raiseTo);
        assertEquals(20, files.findRecentHands(active, 1).get(0).getNetChipChange());
        assertNull(files.findRecentHands(active, 1).get(0).getWinningCategory());
    }

    @Test
    void showdownSplitWritesTieAndTheBalanceAfterThePotIsPaid() throws IOException {
        session.execute(table);
        act(ActionType.CALL);
        act(ActionType.CHECK);
        act(ActionType.CHECK);
        Game game = games.getCurrentGame();
        assertEquals(Stage.RIVER, game.getStage());
        game.clearCommunityCards();
        for (Rank rank : List.of(Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE)) {
            game.addCommunityCard(new Card(rank, Suit.CLUBS));
        }
        game.getHumanPlayer().receiveCards(new Card(Rank.TWO, Suit.HEARTS), new Card(Rank.THREE, Suit.HEARTS));
        game.getPlayers().get(1).receiveCards(new Card(Rank.TWO, Suit.SPADES), new Card(Rank.THREE, Suit.SPADES));
        assertEquals(630, game.getHumanPlayer().getChips());
        act(ActionType.CHECK);
        assertEquals(List.of(Outcome.TIE), files.findRecentOutcomes(active, 10));
        assertEquals(650, files.loadProfile(active).getChips());
        assertEquals(0, files.findRecentHands(active, 1).get(0).getNetChipChange());
        assertEquals(HandCategory.STRAIGHT_FLUSH, files.findRecentHands(active, 1).get(0).getWinningCategory());
    }

    @Test
    void allInBlindsCanFinishAndSaveDuringTheInitialDeal() throws IOException {
        active = "short-stack";
        files.openProfile(new PlayerProfile(active, "Short Stack", "", 20));
        session.execute(new StartHandInputData("Lobby default", 1, 20, 20, 20));
        Game game = games.getCurrentGame();
        assertEquals(Stage.HAND_OVER, game.getStage());
        assertEquals(List.of(Outcome.valueOf(deal.getOutputData().getHumanResult())),
                files.findRecentOutcomes(active, 10));
        assertEquals(game.getHumanPlayer().getChips(), files.loadProfile(active).getChips());
    }

    @Test
    void retryUsesTheSameHandAndProfileEvenIfSelectionChangesAfterTheWrite() throws IOException {
        files.openProfile(new PlayerProfile("bob-id", "Bob", "", 900));
        List<String> attempts = new ArrayList<>();
        session = sessionWithWriter((id, hand, time, outcome, chips) -> {
            attempts.add(id + "/" + hand + "/" + time);
            files.saveResult(id, hand, time, outcome, chips);
            if (attempts.size() <= 2) {
                throw new IOException("Save acknowledgement failed");
            }
        });
        session.execute(table);
        Game aliceGame = games.getCurrentGame();
        act(ActionType.FOLD);
        assertTrue(errors.get(0).contains("Could not save"));
        active = "bob-id";
        session.execute(table);
        assertSame(aliceGame, games.getCurrentGame());
        assertTrue(session.retryPendingSave());
        assertEquals(List.of(attempts.get(0), attempts.get(0), attempts.get(0)), attempts);
        assertEquals(List.of(Outcome.LOSS), files.findRecentOutcomes("alice-id", 10));
        assertEquals(640, files.loadProfile("alice-id").getChips());
        assertTrue(files.findRecentOutcomes("bob-id", 10).isEmpty());
        assertEquals(900, files.loadProfile("bob-id").getChips());
        session.execute(table);
        assertEquals("Bob", games.getCurrentGame().getHumanPlayer().getName());
        assertEquals(890, games.getCurrentGame().getHumanPlayer().getChips());
    }

    @Test
    void insufficientSavedBalanceDoesNotDealOrResetTheProfile() throws IOException {
        active = "short-stack";
        files.openProfile(new PlayerProfile(active, "Short Stack", "", 5));
        session.execute(table);
        assertNull(games.getCurrentGame());
        assertTrue(deal.getErrorMessage().contains("below the big blind"));
        assertEquals(5, files.loadProfile(active).getChips());
        assertTrue(files.findRecentOutcomes(active, 10).isEmpty());
    }

    @Test
    void aProfileNamedBotOneKeepsTheHumanSeatWhenStartingANewTable() throws IOException {
        files.openProfile(new PlayerProfile("bot-name", "Bot 1", "", 700));
        GameViewModel view = new GameViewModel();
        view.saveOpponentData(List.of("Jim", "Janiel", "Janthony", "Jmarcus", "Jabriel", "Jomas"),
                List.of("1000", "1000", "1000", "1000", "1000", "1000"));
        view.setPlayers(2);
        view.setChipValues(10);
        view.setPlayerChips(1000, Map.of());
        GamePresenter presenter = new GamePresenter(view, null, null);
        CallingBotStrategy bots = new CallingBotStrategy();
        session = new ProfileGameSession(games, new StartHandInteractor(games, presenter, bots, new Random(17)),
                new PlayerActionInteractor(games, presenter, bots), () -> files.loadProfile(active),
                files::saveResult, presenter::prepareFailView);
        GameController controller = new GameController(session, session, view);
        controller.gameStarted();
        controller.playerFold();
        active = "bot-name";
        view.setPlayerChips(1000, Map.of());
        controller.gameStarted();
        Game game = games.getCurrentGame();
        assertEquals("Bot 1", game.getHumanPlayer().getName());
        assertNotEquals("Bot 1", game.getPlayers().get(1).getName());
        assertEquals(0, view.getDealer());
        assertEquals("980", view.players.get("player0").get("Chips"));
        controller.playerFold();
        assertEquals(List.of(Outcome.LOSS), files.findRecentOutcomes(active, 10));
        assertEquals(690, files.loadProfile(active).getChips());
    }

    @Test
    void failedFirstDealShowsOnlyTheUsableExitButton() throws Exception {
        active = "short-stack";
        files.openProfile(new PlayerProfile(active, "Short Stack", "", 5));
        SwingUtilities.invokeAndWait(() -> {
            GameViewModel view = new GameViewModel();
            view.setPlayers(2);
            view.setChipValues(10);
            view.setPlayerChips(1000, Map.of());
            GamePresenter presenter = new GamePresenter(view, null, null);
            CallingBotStrategy bots = new CallingBotStrategy();
            session = new ProfileGameSession(games, new StartHandInteractor(games, presenter, bots, new Random(17)),
                    new PlayerActionInteractor(games, presenter, bots), () -> files.loadProfile(active),
                    files::saveResult, presenter::prepareFailView);
            PlayerChoicePanel choices = new PlayerChoicePanel();
            view.addPropertyChangeListener(event -> {
                if ("turnStateChanged".equals(event.getPropertyName())) {
                    choices.setTurnState(view.getTurnState());
                }
            });
            AtomicBoolean exited = new AtomicBoolean();
            choices.setExitToMenuAction(() -> exited.set(true));
            // On a second visit to the table, controls from the last completed hand must also disappear.
            view.setTurnState("handOver");
            new GameController(session, session, view).gameStarted();
            assertTrue(view.getMessage().contains("below the big blind"));
            assertTrue(choices.isVisible());
            JButton[] visible = Arrays.stream(choices.getComponents()).filter(JButton.class::isInstance)
                    .map(JButton.class::cast).filter(JButton::isVisible).toArray(JButton[]::new);
            assertEquals(1, visible.length);
            assertEquals("Exit to Main Menu", visible[0].getText());
            visible[0].doClick(0);
            assertTrue(exited.get());
        });
    }
}
