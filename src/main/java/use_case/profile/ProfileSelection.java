package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;

/** Access to the active player and the local profile selected in Settings. */
public interface ProfileSelection {
    /** Returns the current profile with its latest saved chip balance. */
    PlayerProfile current() throws IOException;

    /** Aggregates for the active player, using only settled hands. */
    PlayerPreferences currentPreferences() throws IOException;

    /**
     * Opens the profile with this ID, using the supplied name and photo only for a new profile.
     * The photo can refer to a bundled resource or to a local image file.
     */
    PlayerProfile open(String id, String name, String photo) throws IOException;
}
