package use_case.view_stats;

import java.io.IOException;
import java.util.List;
import use_case.profile.PlayerPreferences;
import use_case.profile.PlayerPreferenceSource;
import java.util.stream.Collectors;

public interface GameHistoryGateway extends PlayerPreferenceSource {
    enum Outcome {
        WIN, LOSS, TIE
    }

    /**
     * Returns up to limit completed games for this player, newest first.
     */
    List<Outcome> findRecentOutcomes(String playerId, int limit) throws IOException;

    @Override
    default PlayerPreferences getPlayerPreferences(String playerId) throws IOException {
        return new PlayerPreferences(findRecentHands(playerId, Integer.MAX_VALUE));
    }

    /** Legacy sources can still contribute to win rates without inventing a chip change. */
    default List<HandResult> findRecentHands(String playerId, int limit) throws IOException {
        return findRecentOutcomes(playerId, limit).stream()
                .map(HandResult::outcomeOnly).collect(Collectors.toList());
    }
}
