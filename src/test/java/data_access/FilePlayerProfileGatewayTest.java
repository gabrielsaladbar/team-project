package data_access;

import entity.HandCategory;
import entity.PlayerProfile;
import use_case.view_stats.HandResult;
import use_case.view_stats.ViewStatsInteractor;
import interface_adapters.view_stats.ViewStatsPresenter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static use_case.view_stats.GameHistoryGateway.Outcome.LOSS;
import static use_case.view_stats.GameHistoryGateway.Outcome.TIE;
import static use_case.view_stats.GameHistoryGateway.Outcome.WIN;

class FilePlayerProfileGatewayTest {
    @TempDir
    Path directory;

    private FilePlayerProfileGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new FilePlayerProfileGateway(directory);
    }

    @Test
    void createsOneCsvWithIdentityAndOpeningBalanceBeforeAnyGames() throws IOException {
        String name = "Jiaqi, \"Ace\" Zhang";
        String photo = "portraits/头像,1.png";
        gateway.openProfile(new PlayerProfile("alice", name, photo, 1000));

        List<Path> files = csvFiles();
        assertEquals(1, files.size());
        assertEquals(2, Files.readAllLines(files.get(0)).size());
        assertTrue(gateway.findRecentOutcomes("alice", 10).isEmpty());
        PlayerProfile profile = new FilePlayerProfileGateway(directory).loadProfile("alice");
        assertEquals("alice", profile.getId());
        assertEquals(name, profile.getName());
        assertEquals(photo, profile.getPhoto());
        assertEquals(1000, profile.getChips());
    }

    @Test
    void reopeningAnExistingProfilePreservesIdentityHistoryAndLastChipBalance() throws IOException {
        String displayName = "Alice, \"Ace\"\nZhang";
        gateway.openProfile(new PlayerProfile("alice", displayName, "alice.png", 1000));
        gateway.saveResult("alice", "game-1", 100L, WIN, 1250);
        gateway.saveResult("alice", "game-2", 200L, LOSS, 800);

        FilePlayerProfileGateway reopened = new FilePlayerProfileGateway(directory);
        PlayerProfile profile = reopened.openProfile(new PlayerProfile("alice", "Default", "", 1000));

        assertEquals(displayName, profile.getName());
        assertEquals("alice.png", profile.getPhoto());
        assertEquals(800, profile.getChips());
        assertEquals(List.of(LOSS, WIN), reopened.findRecentOutcomes("alice", 10));
        assertEquals(List.of(LOSS), reopened.findRecentOutcomes("alice", 1));
        assertTrue(reopened.findRecentOutcomes("alice", 0).isEmpty());
        long completedRows = Files.readAllLines(csvFiles().get(0)).stream()
                .filter(line -> line.startsWith("GAME,")).count();
        assertEquals(2, completedRows);
    }

    @Test
    void distinctProfileIdsWithTheSameDisplayNameKeepSeparateFilesAndBalances() throws IOException {
        gateway.openProfile(new PlayerProfile("Alice", "Ace", "a.png", 1000));
        gateway.openProfile(new PlayerProfile("alice", "Ace", "b.png", 2000));
        gateway.saveResult("Alice", "table-1", 10L, WIN, 1300);
        gateway.saveResult("alice", "table-1", 10L, LOSS, 1700);

        assertEquals(2, csvFiles().size());
        assertEquals(List.of(WIN), gateway.findRecentOutcomes("Alice", 10));
        assertEquals(List.of(LOSS), gateway.findRecentOutcomes("alice", 10));
        assertEquals(1300, gateway.loadProfile("Alice").getChips());
        assertEquals(1700, gateway.loadProfile("alice").getChips());
    }

    @Test
    void profileIdWithAPathSeparatorStaysInsideTheProfilesDirectory() throws IOException {
        String id = "../nested/ace";
        gateway.openProfile(new PlayerProfile(id, "Ace", "", 100));
        assertEquals(1, csvFiles().size());
        assertEquals(id, gateway.loadProfile(id).getId());
    }

    @Test
    void replayOfACompletedGameIsIdempotentAndConflictingResultsCannotReplaceIt() throws IOException {
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        gateway.saveResult("alice", "g1", 10L, WIN, 1200);
        Path file = csvFiles().get(0);
        byte[] saved = Files.readAllBytes(file);

        gateway.saveResult("alice", "g1", 11L, WIN, 1200);
        assertThrows(IOException.class, () -> gateway.saveResult("alice", "g1", 11L, LOSS, 1200));
        assertThrows(IOException.class, () -> gateway.saveResult("alice", "g1", 11L, WIN, 2000));

        assertArrayEquals(saved, Files.readAllBytes(file));
        assertEquals(List.of(WIN), gateway.findRecentOutcomes("alice", 10));
        assertEquals(1200, gateway.loadProfile("alice").getChips());
    }

    @Test
    void delayedOlderGameAppearsInHistoryWithoutRewindingCurrentBalance() throws IOException {
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        gateway.saveResult("alice", "newer", 200L, TIE, 1200);
        gateway.saveResult("alice", "older", 100L, WIN, 1100);

        assertEquals(1200, gateway.loadProfile("alice").getChips());
        assertEquals(List.of(TIE, WIN), gateway.findRecentOutcomes("alice", 10));
    }

    @Test
    void simultaneousSavesFromSeparateGatewaysRetainBothGames() throws Exception {
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        FilePlayerProfileGateway second = new FilePlayerProfileGateway(directory);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Void> firstWrite = pool.submit(() -> {
                start.await();
                gateway.saveResult("alice", "g1", 100L, WIN, 1100);
                return null;
            });
            Future<Void> secondWrite = pool.submit(() -> {
                start.await();
                second.saveResult("alice", "g2", 200L, LOSS, 900);
                return null;
            });
            start.countDown();
            firstWrite.get(5, TimeUnit.SECONDS);
            secondWrite.get(5, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(List.of(LOSS, WIN), gateway.findRecentOutcomes("alice", 10));
        assertEquals(900, gateway.loadProfile("alice").getChips());
    }

    @Test
    void recentOutcomesIncludeOlderLegacyGamesWithoutInventingChipBalances() throws IOException {
        FileGameHistoryGateway legacy = new FileGameHistoryGateway(directory.resolve("legacy.csv"));
        legacy.saveResult("alice", "old-win", 1L, WIN);
        legacy.saveResult("alice", "old-loss", 2L, LOSS);
        legacy.saveResult("someone-else", "other-game", 3L, TIE);
        FilePlayerProfileGateway combined = new FilePlayerProfileGateway(directory, legacy);
        assertEquals(List.of(LOSS, WIN), combined.findRecentOutcomes("alice", 10));

        PlayerProfile opened = combined.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        assertEquals(1000, opened.getChips());
        combined.saveResult("alice", "new-tie", 10L, TIE, 1000);
        assertEquals(List.of(TIE, LOSS), combined.findRecentOutcomes("alice", 2));
        assertEquals(List.of(TIE, LOSS, WIN), combined.findRecentOutcomes("alice", 10));
        assertEquals(List.of(LOSS, WIN), legacy.findRecentOutcomes("alice", 10));
    }

    @Test
    void zeroIsAValidEndingBalanceAndNegativeAmountsCannotBeSaved() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> new PlayerProfile("alice", "Alice", "", -1));
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        assertThrows(IllegalArgumentException.class, () -> gateway.saveResult("alice", "g1", 10L, LOSS, -1));
        assertTrue(gateway.findRecentOutcomes("alice", 10).isEmpty());
        gateway.saveResult("alice", "g1", 10L, LOSS, 0);
        assertEquals(0, gateway.loadProfile("alice").getChips());
    }

    @Test
    void loadingOrSavingAnUnknownProfileDoesNotCreateACsv() throws IOException {
        assertThrows(IOException.class, () -> gateway.loadProfile("missing"));
        assertThrows(IOException.class, () -> gateway.saveResult("missing", "g1", 10L, WIN, 100));
        assertTrue(csvFiles().isEmpty());
    }

    @Test
    void corruptProfileIsNotOverwrittenWhenOpenedOrUpdated() throws IOException {
        PlayerProfile initial = new PlayerProfile("alice", "Alice", "", 1000);
        gateway.openProfile(initial);
        Path file = csvFiles().get(0);
        byte[] corrupt = { 'b', 'a', 'd' };
        Files.write(file, corrupt);

        assertThrows(IOException.class, () -> gateway.openProfile(initial));
        assertThrows(IOException.class, () -> gateway.saveResult("alice", "g1", 10L, WIN, 1100));
        assertArrayEquals(corrupt, Files.readAllBytes(file));
    }

    @Test
    void oldRowsSurviveMigrationWithoutInventingAmountsOrCategories() throws IOException {
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 900));
        Path csv = csvFiles().get(0);
        Files.write(csv, List.of("recordType,playerId,name,photo,gameId,finishedAtMillis,outcome,chipBalance",
                "PROFILE,alice,Alice,,,,,900", "GAME,alice,,,h1,1,LOSS,900"));

        assertEquals("green", gateway.loadProfile("alice").getAppearance().getTable());
        assertEquals("red", gateway.loadProfile("alice").getAppearance().getCardBack());
        assertEquals(List.of(LOSS), gateway.findRecentOutcomes("alice", 10));
        gateway.saveResult("alice", "h2", 2L, new HandResult(WIN, 100, HandCategory.ONE_PAIR), 1000);
        FilePlayerProfileGateway reopened = new FilePlayerProfileGateway(directory);
        List<HandResult> hands = reopened.findRecentHands("alice", 10);
        assertEquals(100, hands.get(0).getNetChipChange());
        assertEquals(HandCategory.ONE_PAIR, hands.get(0).getWinningCategory());
        assertNull(hands.get(1).getNetChipChange());
        assertTrue(Files.readAllLines(csv).contains("GAME,alice,,,h1,1,LOSS,900,,,,,,,"));
        assertTrue(Files.readAllLines(csv).contains("GAME,alice,,,h2,2,WIN,1000,100,ONE_PAIR,,,,,"));
    }

    @Test
    void biggestGainsUseTheLastTenCompletedHandsAndTheMatchingCategories() throws IOException {
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        gateway.saveResult("alice", "h1", 1, new HandResult(WIN, 400, HandCategory.FLUSH), 1400);
        for (int i = 2; i <= 9; i++) {
            gateway.saveResult("alice", "h" + i, i, new HandResult(TIE, 0, HandCategory.TWO_PAIR), 1400);
        }
        gateway.saveResult("alice", "h10", 10, new HandResult(WIN, 60, HandCategory.THREE_OF_A_KIND), 1460);
        gateway.saveResult("alice", "h11", 11, new HandResult(LOSS, -10, HandCategory.ONE_PAIR), 1450);

        List<String> messages = new ArrayList<>();
        new ViewStatsInteractor(gateway, new ViewStatsPresenter(messages::add)).execute("alice");
        String display = messages.get(0);
        assertTrue(display.contains("Last hand: -10 chips"));
        assertTrue(display.contains("Best hand gain: +400 chips (flush)"));
        assertTrue(display.contains("Best gain (last 10 hands): +60 chips (three of a kind)"));
    }

    @Test
    void retryCannotChangeARecordedAmountOrHandCategory() throws IOException {
        gateway.openProfile(new PlayerProfile("alice", "Alice", "", 1000));
        HandResult win = new HandResult(WIN, 80, null);
        gateway.saveResult("alice", "a", 1, win, 1080);
        gateway.saveResult("alice", "a", 2, win, 1080);
        assertThrows(IOException.class, () -> gateway.saveResult("alice", "a", 2,
                new HandResult(WIN, 81, null), 1080));
        assertThrows(IOException.class, () -> gateway.saveResult("alice", "a", 2,
                new HandResult(WIN, 80, HandCategory.FLUSH), 1080));
        assertEquals(1, gateway.findRecentHands("alice", 10).size());
    }

    private List<Path> csvFiles() throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(path -> path.getFileName().toString().endsWith(".csv"))
                    .collect(Collectors.toList());
        }
    }
}
