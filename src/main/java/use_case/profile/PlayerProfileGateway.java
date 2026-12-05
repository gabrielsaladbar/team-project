package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;

public interface PlayerProfileGateway extends PlayerPreferenceSource {
    PlayerProfile openProfile(PlayerProfile initial) throws IOException;

    PlayerProfile loadProfile(String id) throws IOException;
}
