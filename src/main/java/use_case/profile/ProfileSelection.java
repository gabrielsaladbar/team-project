package use_case.profile;

import entity.PlayerProfile;
import java.io.IOException;
import java.util.List;

/** Access to the active player and the local profile selected in Settings. */
public interface ProfileSelection {
    /** Returns the current profile with its latest saved chip balance, or null before selection. */
    PlayerProfile current() throws IOException;

    PlayerProfile updateAppearance(String expectedId, String table, String cardBack) throws IOException;

    /** Aggregates for the active player, using only settled hands. */
    PlayerPreferences currentPreferences() throws IOException;

    List<ProfilePreview> listProfiles() throws IOException;

    /** Selects an existing profile without creating a new one. */
    PlayerProfile select(String id) throws IOException;

    /** Updates the active profile. A null value keeps the saved field. */
    PlayerProfile updateCurrent(String name, String photo) throws IOException;

    /** Deletes the active profile and returns its replacement, or null if none remain. */
    PlayerProfile deleteCurrent(String expectedId) throws IOException;

    /**
     * Opens the profile with this ID, using the supplied name and photo only for a new profile.
     * The photo can refer to a bundled resource or to a local image file.
     */
    PlayerProfile open(String id, String name, String photo) throws IOException;
}
