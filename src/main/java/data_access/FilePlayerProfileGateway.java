package data_access;

import entity.Appearance;

import entity.HandCategory;
import entity.PlayerProfile;
import entity.PlayerDecision;
import use_case.hand_odds.HandOddsGateway;
import use_case.view_stats.HandResult;
import use_case.profile.PlayerProfileGateway;
import use_case.profile.ProfilePreview;
import use_case.view_stats.GameHistoryGateway;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.DirectoryStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One local CSV per player, with a profile row followed by completed-game rows. */
public final class FilePlayerProfileGateway implements GameHistoryGateway, PlayerProfileGateway {
    private static final List<String> HEADER = List.of("recordType", "playerId", "name", "photo",
            "gameId", "finishedAtMillis", "outcome", "chipBalance", "netChipChange", "winningHandCategory", "decisions",
            "allTimeWinRate", "lastFiveWinRate", "selectedTable", "selectedCardBack");
    private static final List<String> DECISIONS_HEADER = HEADER.subList(0, 13);
    private static final List<String> HAND_STATS_HEADER = HEADER.subList(0, 10);
    private static final List<String> OLD_HEADER = HEADER.subList(0, 8);
    // Doubled quotes escape a literal quote. Quoted fields may span lines.
    private static final Pattern CSV_FIELD = Pattern.compile(
            "(?:\"((?:[^\"]++|\"\")*+)\"|([^\",\\r\\n]*))(,|\\r\\n|\\n|\\r|\\z)");
    private final Path directory;
    private final GameHistoryGateway legacyHistory;

    public FilePlayerProfileGateway(Path directory) {
        this(directory, (id, limit) -> List.of());
    }

    /** Old shared-file history predates the games written by this gateway. */
    public FilePlayerProfileGateway(Path directory, GameHistoryGateway legacyHistory) {
        this.directory = Objects.requireNonNull(directory).toAbsolutePath();
        this.legacyHistory = Objects.requireNonNull(legacyHistory);
    }

    /** A new profile has an identity and opening balance, and zero completed games. */
    @Override
    public PlayerProfile openProfile(PlayerProfile initial) throws IOException {
        Path file = profileFile(initial.getId());
        return withWriteLock(file, () -> {
            try {
                return read(file, initial.getId()).profile;
            } catch (NoSuchFileException missing) {
                write(file, initial, new LinkedHashMap<>());
                return initial;
            }
        });
    }

    @Override
    public PlayerProfile loadProfile(String playerId) throws IOException {
        return read(profileFile(playerId), playerId).profile;
    }

    @Override
    public PlayerProfile updateProfile(String id, String name, String photo) throws IOException {
        Path file = profileFile(id);
        return withWriteLock(file, () -> {
            ProfileData data = read(file, id);
            PlayerProfile saved = data.profile;
            PlayerProfile updated = new PlayerProfile(id, name == null ? saved.getName() : name,
                    photo == null ? saved.getPhoto() : photo, saved.getChips(), saved.getAppearance());
            write(file, updated, data.games);
            return updated;
        });
    }

    @Override
    public PlayerProfile updateAppearance(String id, String table, String cardBack) throws IOException {
        Path file = profileFile(id);
        return withWriteLock(file, () -> {
            ProfileData data = read(file, id);
            PlayerProfile saved = data.profile;
            Appearance current = saved.getAppearance();
            Appearance appearance = new Appearance(table == null ? current.getTable() : table,
                    cardBack == null ? current.getCardBack() : cardBack);
            PlayerProfile updated = new PlayerProfile(id, saved.getName(), saved.getPhoto(), saved.getChips(), appearance);
            write(file, updated, data.games);
            return updated;
        });
    }

    @Override
    public void deleteProfile(String id) throws IOException {
        Path file = profileFile(id);
        withWriteLock(file, () -> {
            Files.deleteIfExists(file);
            return null;
        });
    }

    @Override
    public List<ProfilePreview> listProfiles() throws IOException {
        List<ProfilePreview> previews = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "profile-*.csv")) {
            for (Path file : files) {
                if (Files.isRegularFile(file) && file.getFileName().toString().matches("profile-[0-9a-f]{64}\\.csv")) {
                    ProfileData data = read(file, null);
                    int savedHands = data.games.size();
                    int olderHands = legacyHistory.findRecentHands(data.profile.getId(),
                            Integer.MAX_VALUE - savedHands).size();
                    previews.add(new ProfilePreview(data.profile, savedHands + olderHands));
                }
            }
        } catch (NoSuchFileException missing) {
            if (Files.notExists(directory)) {
                return List.of();
            }
            throw missing;
        }
        previews.sort(Comparator.comparing((ProfilePreview preview) -> preview.getProfile().getName(),
                String.CASE_INSENSITIVE_ORDER).thenComparing(preview -> preview.getProfile().getId()));
        return previews;
    }

    public void saveResult(String playerId, String gameId, long finishedAtMillis,
                           Outcome outcome, int endingChips) throws IOException {
        saveResult(playerId, gameId, finishedAtMillis, HandResult.outcomeOnly(outcome), endingChips);
    }

    public void saveResult(String playerId, String gameId, long finishedAtMillis,
                           HandResult result, int endingChips) throws IOException {
        if (gameId == null || gameId.isBlank() || endingChips < 0) {
            throw new IllegalArgumentException("A game needs an ID and a nonnegative ending balance.");
        }
        Objects.requireNonNull(result, "result");
        Path file = profileFile(playerId);
        withWriteLock(file, () -> {
            ProfileData data = read(file, playerId);
            GameRow previous = data.games.get(gameId);
            if (previous != null) {
                if (!previous.matches(result, endingChips)) {
                    throw new IOException("A different result is already saved for game " + gameId);
                }
                return null;
            }
            data.games.put(gameId, new GameRow(finishedAtMillis, result, endingChips));
            PlayerProfile player = data.profile;
            int currentChips = data.latestGame().chips;
            write(file, new PlayerProfile(playerId, player.getName(), player.getPhoto(), currentChips, player.getAppearance()),
                    data.games);
            return null;
        });
    }

    @Override
    public List<Outcome> findRecentOutcomes(String playerId, int limit) throws IOException {
        List<Outcome> outcomes = new ArrayList<>();
        for (HandResult hand : findRecentHands(playerId, limit)) {
            outcomes.add(hand.getOutcome());
        }
        return outcomes;
    }

    @Override
    public List<HandResult> findRecentHands(String playerId, int limit) throws IOException {
        if (limit < 0) {
            throw new IllegalArgumentException("Limit must be zero or greater.");
        }
        List<GameRow> games = new ArrayList<>();
        try {
            games.addAll(read(profileFile(playerId), playerId).games.values());
        } catch (NoSuchFileException missing) {
            // A returning player can have legacy history before first opening a profile.
        }
        // A stable sort followed by reversal puts the last save first when timestamps tie.
        games.sort(Comparator.comparingLong(game -> game.finishedAt));
        Collections.reverse(games);
        List<HandResult> hands = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, games.size()); i++) {
            hands.add(games.get(i).result);
        }
        if (hands.size() < limit) {
            hands.addAll(legacyHistory.findRecentHands(playerId, limit - hands.size()));
        }
        return hands;
    }

    /**
     * Labels missing decisions from one settled hand. Querying outside the file lock lets play
     * continue. The fresh read under lock retains concurrently saved hands and earlier labels.
     */
    public void fillMissingOdds(String playerId, String handId, HandOddsGateway odds)
            throws IOException, InterruptedException {
        Path file = profileFile(playerId);
        GameRow saved = read(file, playerId).games.get(handId);
        if (saved == null) { throw new IOException("Unknown hand: " + handId); }
        Map<String, Double> labels = new LinkedHashMap<>();
        IOException failure = null;
        for (PlayerDecision d : saved.result.getDecisions()) {
            String key = oddsKey(d);
            if (d.winProbability == null && !labels.containsKey(key)) {
                try {
                    double probability = odds.getWinProbability(d.holeCards, d.board, d.opponents);
                    if (!Double.isFinite(probability) || probability < 0 || probability > 1) {
                        throw new IOException("Odds provider returned an invalid probability");
                    }
                    labels.put(key, probability);
                } catch (IOException unavailable) {
                    failure = unavailable;
                    break;
                }
            }
        }
        if (!labels.isEmpty()) {
            withWriteLock(file, () -> {
                ProfileData data = read(file, playerId);
                GameRow row = data.games.get(handId);
                if (row == null) { throw new IOException("Unknown hand: " + handId); }
                List<PlayerDecision> updated = new ArrayList<>();
                for (PlayerDecision d : row.result.getDecisions()) {
                    Double value = labels.get(oddsKey(d));
                    updated.add(d.winProbability == null && value != null ? d.withProbability(value) : d);
                }
                HandResult result = new HandResult(row.result.getOutcome(), row.result.getNetChipChange(),
                        row.result.getWinningCategory(), updated);
                data.games.put(handId, new GameRow(row.finishedAt, result, row.chips));
                write(file, data.profile, data.games);
                return null;
            });
        }
        if (failure != null) { throw failure; }
    }

    /** Batch retry for a returning player's historical hands, with the same per-hand cache. */
    public void fillMissingOdds(String playerId, HandOddsGateway odds) throws IOException, InterruptedException {
        ProfileData data = read(profileFile(playerId), playerId);
        for (Map.Entry<String, GameRow> entry : data.games.entrySet()) {
            if (entry.getValue().result.getDecisions().stream().anyMatch(d -> d.winProbability == null)) {
                fillMissingOdds(playerId, entry.getKey(), odds);
            }
        }
    }

    private static String oddsKey(PlayerDecision d) {
        return d.holeCards + "/" + d.board + "/" + d.opponents;
    }

    private Path profileFile(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("A profile needs an ID.");
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(id.getBytes(StandardCharsets.UTF_8));
            return directory.resolve(String.format("profile-%064x.csv", new BigInteger(1, hash)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("The Java runtime must support SHA-256.", impossible);
        }
    }

    @FunctionalInterface
    private interface FileOperation<T> {
        T run() throws IOException;
    }

    // Serialize writers in this JVM, and lock a stable sibling across processes during replacement.
    private static synchronized <T> T withWriteLock(Path file, FileOperation<T> operation) throws IOException {
        Files.createDirectories(file.getParent());
        Path lockFile = file.resolveSibling(file.getFileName() + ".lock");
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock ignored = channel.lock()) {
            return operation.run();
        }
    }

    private ProfileData read(Path file, String expectedId) throws IOException {
        List<List<String>> rows = parseCsv(Files.readString(file));
        if (rows.size() < 2 || !(HEADER.equals(rows.get(0)) || DECISIONS_HEADER.equals(rows.get(0))
                || HAND_STATS_HEADER.equals(rows.get(0))
                || OLD_HEADER.equals(rows.get(0)))) {
            throw new IOException("Invalid player profile CSV header or missing profile.");
        }
        int columns = rows.get(0).size();
        List<String> profile = rows.get(1);
        if (profile.size() != columns || !"PROFILE".equals(profile.get(0))
                || profile.get(1).isBlank() || !profile.subList(4, 7).equals(List.of("", "", ""))) {
            throw new IOException("Invalid player profile row.");
        }
        String playerId = profile.get(1);
        if (expectedId == null ? !file.equals(profileFile(playerId)) : !expectedId.equals(playerId)) {
            throw new IOException("Profile ID does not match its file.");
        }
        try {
            ProfileData data = new ProfileData(new PlayerProfile(playerId, profile.get(2),
                    profile.get(3), Integer.parseInt(profile.get(7)), columns == HEADER.size()
                    ? new Appearance(profile.get(13), profile.get(14)) : Appearance.DEFAULT));
            for (int i = 2; i < rows.size(); i++) {
                List<String> fields = rows.get(i);
                if (fields.size() != columns || !"GAME".equals(fields.get(0))
                        || !playerId.equals(fields.get(1)) || !fields.get(2).isEmpty()
                        || !fields.get(3).isEmpty() || fields.get(4).isBlank()) {
                    throw new IOException("Invalid game row " + (i + 1));
                }
                Integer change = null;
                HandCategory category = null;
                if (columns >= HAND_STATS_HEADER.size()) {
                    if (!fields.get(8).isEmpty()) {
                        change = Integer.valueOf(fields.get(8));
                    }
                    if (!fields.get(9).isEmpty()) {
                        category = HandCategory.valueOf(fields.get(9));
                    }
                }
                List<PlayerDecision> decisions = columns >= DECISIONS_HEADER.size()
                        ? DecisionJson.decode(fields.get(10)) : List.of();
                HandResult result = new HandResult(Outcome.valueOf(fields.get(6)), change, category, decisions);
                GameRow game = new GameRow(Long.parseLong(fields.get(5)), result, Integer.parseInt(fields.get(7)));
                if (game.chips < 0 || data.games.put(fields.get(4), game) != null) {
                    throw new IOException("Invalid balance or duplicate game in row " + (i + 1));
                }
            }
            if (!data.games.isEmpty() && data.latestGame().chips != data.profile.getChips()) {
                throw new IOException("The profile balance differs from its most recent game's balance.");
            }
            return data;
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Invalid player profile or game data.", malformed);
        }
    }

    private List<String> profileWinRates(String id, Map<String, GameRow> games) {
        List<GameRow> sorted = new ArrayList<>(games.values());
        sorted.sort(Comparator.comparingLong(row -> row.finishedAt));
        Collections.reverse(sorted);
        List<Outcome> outcomes = new ArrayList<>();
        for (GameRow row : sorted) { outcomes.add(row.result.getOutcome()); }
        try {
            outcomes.addAll(legacyHistory.findRecentOutcomes(id, Integer.MAX_VALUE));
        } catch (IOException unavailableHistory) {
            // Saving the new hand must remain possible even when legacy history is unavailable.
            return List.of("", "");
        }
        return List.of(winFraction(outcomes), winFraction(outcomes.subList(0, Math.min(5, outcomes.size()))));
    }

    private static String winFraction(List<Outcome> outcomes) {
        return outcomes.isEmpty() ? ""
                : Double.toString((double) Collections.frequency(outcomes, Outcome.WIN) / outcomes.size());
    }

    private void write(Path file, PlayerProfile profile, Map<String, GameRow> games) throws IOException {
        List<String> rates = profileWinRates(profile.getId(), games);
        Path temp = Files.createTempFile(file.getParent(), "profile-update-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temp)) {
                writeRow(writer, HEADER);
                writeRow(writer, List.of("PROFILE", profile.getId(), profile.getName(), profile.getPhoto(),
                        "", "", "", String.valueOf(profile.getChips()), "", "", "", rates.get(0), rates.get(1),
                        profile.getAppearance().getTable(), profile.getAppearance().getCardBack()));
                for (Map.Entry<String, GameRow> entry : games.entrySet()) {
                    GameRow game = entry.getValue();
                    writeRow(writer, List.of("GAME", profile.getId(), "", "", entry.getKey(),
                            String.valueOf(game.finishedAt), game.result.getOutcome().name(), String.valueOf(game.chips),
                            Objects.toString(game.result.getNetChipChange(), ""),
                            Objects.toString(game.result.getWinningCategory(), ""), DecisionJson.encode(game.result.getDecisions()),
                            "", "", "", ""));
                }
            }
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void writeRow(BufferedWriter writer, List<String> row) throws IOException {
        String separator = "";
        for (String value : row) {
            writer.write(separator);
            if (value.contains(",") || value.contains("\"") || value.contains("\r") || value.contains("\n")) {
                writer.write("\"" + value.replace("\"", "\"\"") + "\"");
            } else {
                writer.write(value);
            }
            separator = ",";
        }
        writer.newLine();
    }

    private static List<List<String>> parseCsv(String text) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        Matcher matcher = CSV_FIELD.matcher(text);
        int offset = 0;
        while (offset < text.length()) {
            if (!matcher.region(offset, text.length()).lookingAt()) {
                throw new IOException("Malformed CSV quoting in record " + (rows.size() + 1));
            }
            String quoted = matcher.group(1);
            row.add(quoted == null ? matcher.group(2) : quoted.replace("\"\"", "\""));
            offset = matcher.end();
            if (",".equals(matcher.group(3))) {
                if (offset == text.length()) {
                    row.add("");
                    rows.add(row);
                }
            } else {
                rows.add(row);
                row = new ArrayList<>();
            }
        }
        return rows;
    }

    private static final class ProfileData {
        private final PlayerProfile profile;
        private final Map<String, GameRow> games = new LinkedHashMap<>();

        private ProfileData(PlayerProfile profile) {
            this.profile = profile;
        }

        private GameRow latestGame() {
            GameRow latest = null;
            for (GameRow game : games.values()) {
                if (latest == null || game.finishedAt >= latest.finishedAt) {
                    latest = game;
                }
            }
            return latest;
        }
    }

    private static final class GameRow {
        private final long finishedAt;
        private final HandResult result;
        private final int chips;

        // Older callers supply only the outcome and ending balance when retrying a save.
        private boolean matches(HandResult incoming, int endingChips) {
            if (endingChips != chips || incoming.getOutcome() != result.getOutcome()) {
                return false;
            }
            if (!incoming.getDecisions().isEmpty()) {
                if (incoming.getDecisions().size() != result.getDecisions().size()) { return false; }
                for (int i = 0; i < result.getDecisions().size(); i++) {
                    if (!result.getDecisions().get(i).matchesRetry(incoming.getDecisions().get(i))) { return false; }
                }
            }
            return incoming.getNetChipChange() == null
                    || (incoming.getNetChipChange().equals(result.getNetChipChange())
                    && incoming.getWinningCategory() == result.getWinningCategory());
        }

        private GameRow(long finishedAt, HandResult result, int chips) {
            this.finishedAt = finishedAt;
            this.result = result;
            this.chips = chips;
        }
    }
}
