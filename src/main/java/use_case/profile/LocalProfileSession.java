package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;

/** Keeps the selected player's identity while reading their latest settled balance from disk. */
public final class LocalProfileSession implements ProfileSelection {
    private final PlayerProfileGateway profiles;
    private final PlayerProfile initial;
    private String selectedId;

    public LocalProfileSession(PlayerProfileGateway profiles, PlayerProfile initial) {
        this.profiles = profiles;
        this.initial = initial;
    }

    @Override
    public PlayerProfile current() throws IOException {
        if (selectedId == null) {
            return open(initial.getId(), initial.getName(), initial.getPhoto());
        }
        return profiles.loadProfile(selectedId);
    }

    @Override
    public PlayerProfile open(String id, String name, String photo) throws IOException {
        PlayerProfile profile = profiles.openProfile(new PlayerProfile(id, name, photo, initial.getChips()));
        selectedId = profile.getId();
        return profile;
    }
}
