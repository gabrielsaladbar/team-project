package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;
import java.util.List;

public interface PlayerProfileGateway extends PlayerPreferenceSource {
    PlayerProfile openProfile(PlayerProfile initial) throws IOException;

    PlayerProfile loadProfile(String id) throws IOException;

    /** Updates identity fields. A null value keeps the saved field. */
    PlayerProfile updateProfile(String id, String name, String photo) throws IOException;

    /** Updates one or both appearance IDs. Null keeps the saved choice. */
    PlayerProfile updateAppearance(String id, String table, String cardBack) throws IOException;

    void deleteProfile(String id) throws IOException;

    List<ProfilePreview> listProfiles() throws IOException;
}
