package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;
import java.util.List;

public interface PlayerProfileGateway extends PlayerPreferenceSource {
    PlayerProfile openProfile(PlayerProfile initial) throws IOException;

    PlayerProfile loadProfile(String id) throws IOException;

    List<ProfilePreview> listProfiles() throws IOException;
}
