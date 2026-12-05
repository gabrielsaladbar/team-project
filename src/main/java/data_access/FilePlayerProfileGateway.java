package data_access;

import entity.PlayerProfile;
import use_case.profile.PlayerProfileGateway;
import use_case.view_stats.GameHistoryGateway;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
            "gameId", "finishedAtMillis", "outcome", "chipBalance");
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

    public void saveResult(String playerId, String gameId, long finishedAtMillis,
                           Outcome outcome, int endingChips) throws IOException {
        if (gameId == null || gameId.isBlank() || endingChips < 0) {
            throw new IllegalArgumentException("A game needs an ID and a nonnegative ending balance.");
        }
        Objects.requireNonNull(outcome, "outcome");
        Path file = profileFile(playerId);
        withWriteLock(file, () -> {
            ProfileData data = read(file, playerId);
            GameRow previous = data.games.get(gameId);
            if (previous != null) {
                if (previous.outcome != outcome || previous.chips != endingChips) {
                    throw new IOException("A different result is already saved for game " + gameId);
                }
                return null;
            }
            data.games.put(gameId, new GameRow(finishedAtMillis, outcome, endingChips));
            PlayerProfile player = data.profile;
            int currentChips = data.latestGame().chips;
            write(file, new PlayerProfile(playerId, player.getName(), player.getPhoto(), currentChips),
                    data.games);
            return null;
        });
    }

    @Override
    public List<Outcome> findRecentOutcomes(String playerId, int limit) throws IOException {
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
        List<Outcome> outcomes = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, games.size()); i++) {
            outcomes.add(games.get(i).outcome);
        }
        if (outcomes.size() < limit) {
            outcomes.addAll(legacyHistory.findRecentOutcomes(playerId, limit - outcomes.size()));
        }
        return outcomes;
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

    private static ProfileData read(Path file, String expectedId) throws IOException {
        List<List<String>> rows = parseCsv(Files.readString(file));
        if (rows.size() < 2 || !HEADER.equals(rows.get(0))) {
            throw new IOException("Invalid player profile CSV header or missing profile.");
        }
        List<String> profile = rows.get(1);
        if (profile.size() != HEADER.size() || !"PROFILE".equals(profile.get(0))
                || !expectedId.equals(profile.get(1)) || !profile.subList(4, 7).equals(List.of("", "", ""))) {
            throw new IOException("Invalid player profile row.");
        }
        try {
            ProfileData data = new ProfileData(new PlayerProfile(expectedId, profile.get(2),
                    profile.get(3), Integer.parseInt(profile.get(7))));
            for (int i = 2; i < rows.size(); i++) {
                List<String> fields = rows.get(i);
                if (fields.size() != HEADER.size() || !"GAME".equals(fields.get(0))
                        || !expectedId.equals(fields.get(1)) || !fields.get(2).isEmpty()
                        || !fields.get(3).isEmpty() || fields.get(4).isBlank()) {
                    throw new IOException("Invalid game row " + (i + 1));
                }
                GameRow game = new GameRow(Long.parseLong(fields.get(5)), Outcome.valueOf(fields.get(6)),
                        Integer.parseInt(fields.get(7)));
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

    private static void write(Path file, PlayerProfile profile, Map<String, GameRow> games) throws IOException {
        Path temp = Files.createTempFile(file.getParent(), "profile-update-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temp)) {
                writeRow(writer, HEADER);
                writeRow(writer, List.of("PROFILE", profile.getId(), profile.getName(), profile.getPhoto(),
                        "", "", "", String.valueOf(profile.getChips())));
                for (Map.Entry<String, GameRow> entry : games.entrySet()) {
                    GameRow game = entry.getValue();
                    writeRow(writer, List.of("GAME", profile.getId(), "", "", entry.getKey(),
                            String.valueOf(game.finishedAt), game.outcome.name(), String.valueOf(game.chips)));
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
        private final Outcome outcome;
        private final int chips;

        private GameRow(long finishedAt, Outcome outcome, int chips) {
            this.finishedAt = finishedAt;
            this.outcome = outcome;
            this.chips = chips;
        }
    }
}
