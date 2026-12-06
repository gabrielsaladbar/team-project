package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;
import java.util.List;

/** Keeps the selected player's identity while reading their latest settled balance from disk. */
public final class LocalProfileSession implements ProfileSelection {
    private final PlayerProfileGateway profiles;
    private final PlayerProfile initial;
    private String selectedId;
    private boolean needsProfile;

    public LocalProfileSession(PlayerProfileGateway profiles, PlayerProfile initial) {
        this.profiles = profiles;
        this.initial = initial;
    }

    @Override
    public PlayerProfile current() throws IOException {
        if (selectedId == null) {
            if (needsProfile) {
                throw new IOException("Create or select a profile in Settings.");
            }
            return open(initial.getId(), initial.getName(), initial.getPhoto());
        }
        return profiles.loadProfile(selectedId);
    }

    @Override
    public PlayerPreferences currentPreferences() throws IOException {
        if (selectedId == null) {
            current();
        }
        return profiles.getPlayerPreferences(selectedId);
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
        if (selectedId == null) {
            current();
        }
        return profiles.updateProfile(selectedId, name, photo);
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
        needsProfile = replacement == null;
        return replacement;
    }

    @Override
    public PlayerProfile open(String id, String name, String photo) throws IOException {
        String displayName = (name == null || name.isBlank()) ? id : name.strip();
        String photoReference = (photo == null || photo.isBlank())
                ? initial.getPhoto()
                : photo.strip();

        PlayerProfile newProfile = new PlayerProfile(
                id, displayName, photoReference, initial.getChips());

        PlayerProfile savedProfile = profiles.openProfile(newProfile);
        selectedId = savedProfile.getId();
        return savedProfile;
    }
}
