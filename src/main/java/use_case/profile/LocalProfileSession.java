package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;
import java.util.List;

/** Keeps the selected player's identity while reading their latest settled balance from disk. */
public final class LocalProfileSession implements ProfileSelection {
    private final PlayerProfileGateway profiles;
    private final String defaultPhoto;
    private final int startingChips;
    private String selectedId;

    public LocalProfileSession(PlayerProfileGateway profiles, String defaultPhoto, int startingChips) {
        this.profiles = profiles;
        this.defaultPhoto = defaultPhoto;
        this.startingChips = startingChips;
    }

    @Override
    public PlayerProfile current() throws IOException {
        return selectedId == null ? null : profiles.loadProfile(selectedId);
    }

    @Override
    public PlayerProfile updateAppearance(String expectedId, String table, String cardBack) throws IOException {
        if (!requireSelectedId().equals(expectedId)) {
            throw new IOException("The selected profile has changed.");
        }
        return profiles.updateAppearance(expectedId, table, cardBack);
    }

    @Override
    public PlayerPreferences currentPreferences() throws IOException {
        return profiles.getPlayerPreferences(requireSelectedId());
    }

    @Override
    public List<ProfilePreview> listProfiles() throws IOException {
        return profiles.listProfiles();
    }

    @Override
    public PlayerProfile select(String id) throws IOException {
        PlayerProfile savedProfile = profiles.loadProfile(id);
        selectedId = savedProfile.getId();
        return savedProfile;
    }

    @Override
    public PlayerProfile updateCurrent(String name, String photo) throws IOException {
        return profiles.updateProfile(requireSelectedId(), name, photo);
    }

    private String requireSelectedId() throws IOException {
        if (selectedId == null) {
            throw new IOException("Create or select a profile in Settings.");
        }
        return selectedId;
    }

    @Override
    public PlayerProfile deleteCurrent(String expectedId) throws IOException {
        if (selectedId == null || !selectedId.equals(expectedId)) {
            throw new IOException("The selected profile has changed.");
        }
        PlayerProfile replacement = profiles.listProfiles().stream()
                .map(ProfilePreview::getProfile)
                .filter(profile -> !profile.getId().equals(expectedId))
                .findFirst().orElse(null);
        profiles.deleteProfile(expectedId);
        selectedId = replacement == null ? null : replacement.getId();
        return replacement;
    }

    @Override
    public PlayerProfile open(String id, String name, String photo) throws IOException {
        String displayName = (name == null || name.isBlank()) ? id : name.strip();
        String photoReference = (photo == null || photo.isBlank())
                ? defaultPhoto
                : photo.strip();

        PlayerProfile newProfile = new PlayerProfile(
                id, displayName, photoReference, startingChips);

        PlayerProfile savedProfile = profiles.openProfile(newProfile);
        selectedId = savedProfile.getId();
        return savedProfile;
    }
}
