package use_case.profile;

import entity.PlayerProfile;

/** Saved identity, settled chip balance, and completed-hand count. */
public final class ProfilePreview {
    private final PlayerProfile profile;
    private final int handsPlayed;

    public ProfilePreview(PlayerProfile profile, int handsPlayed) {
        this.profile = profile;
        this.handsPlayed = handsPlayed;
    }

    public PlayerProfile getProfile() {
        return profile;
    }

    public int getHandsPlayed() {
        return handsPlayed;
    }
}
