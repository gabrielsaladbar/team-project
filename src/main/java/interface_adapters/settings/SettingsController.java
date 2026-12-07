package interface_adapters.settings;

import entity.PlayerProfile;
import interface_adapters.view_stats.ViewStatsController;
import java.io.IOException;
import java.util.List;
import use_case.profile.ProfilePreview;
import use_case.profile.ProfileSelection;

public class SettingsController {

    private final SettingsPresenter settingsPresenter;
    private final ViewStatsController statsController;
    private final String fixedPlayerId;
    private final SettingsViewModel viewModel;
    private final ProfileSelection profiles;

    public SettingsController(SettingsPresenter settingsPresenter,
                              ViewStatsController statsController, String playerId) {
        this.settingsPresenter = settingsPresenter;
        this.statsController = statsController;
        this.fixedPlayerId = playerId;
        this.viewModel = null;
        this.profiles = null;
    }

    public SettingsController(SettingsPresenter settingsPresenter, ViewStatsController statsController,
                              SettingsViewModel viewModel, ProfileSelection profiles) {
        this.settingsPresenter = settingsPresenter;
        this.statsController = statsController;
        this.fixedPlayerId = null;
        this.viewModel = viewModel;
        this.profiles = profiles;
    }

    public void refreshStats() {
        if (profiles == null) {
            statsController.viewStats(fixedPlayerId);
            return;
        }
        try {
            PlayerProfile profile = profiles.current();
            if (profile == null) {
                List<ProfilePreview> saved = profiles.listProfiles();
                viewModel.setSavedProfilesAvailable(!saved.isEmpty());
                if (saved.size() == 1) {
                    profile = profiles.select(saved.get(0).getProfile().getId());
                }
            }
            if (profile != null) {
                display(profile);
            }
        } catch (IOException e) {
            viewModel.setProfileError("Couldn't open the current profile. Create or select one in Settings.");
        }
    }

    public void openProfile(String id, String name, String photo) {
        if (profiles == null) {
            return;
        }
        if (id.isBlank()) {
            viewModel.setProfileError("Enter a profile ID.");
            return;
        }
        String playerId = id.strip();
        try {
            display(profiles.open(playerId, name.isBlank() ? playerId : name.strip(),
                    photo.isBlank() ? SettingsViewModel.USER_PFP : photo.strip()));
        } catch (IllegalArgumentException e) {
            viewModel.setProfileError(e.getMessage());
        } catch (IOException e) {
            viewModel.setProfileError("Couldn't open that profile. Please try again.");
        }
    }

    public List<ProfilePreview> listProfiles() throws IOException {
        return profiles == null ? List.of() : profiles.listProfiles();
    }

    public boolean selectProfile(String id) {
        try {
            display(profiles.select(id));
            return true;
        } catch (IOException e) {
            viewModel.setProfileError("Couldn't open that saved profile. Please try again.");
            return false;
        }
    }

    public void setProfileName(String name) {
        if (name.isBlank()) {
            viewModel.setProfileError("Enter a display name.");
            return;
        }
        updateProfile(name.strip(), null);
    }

    public void setProfilePhoto(String photo) {
        if (photo.isBlank()) {
            viewModel.setProfileError("Choose a profile photo.");
            return;
        }
        updateProfile(null, photo.strip());
    }

    private void updateProfile(String name, String photo) {
        try {
            viewModel.setProfile(profiles.updateCurrent(name, photo));
        } catch (IOException e) {
            viewModel.setProfileError("Couldn't save the profile changes.");
        }
    }

    public void deleteProfile(String expectedId) {
        try {
            PlayerProfile replacement = profiles.deleteCurrent(expectedId);
            if (replacement == null) {
                viewModel.setSavedProfilesAvailable(false);
                viewModel.setProfile(null);
                viewModel.setStatsMessage("");
                viewModel.setRecentHands(List.of());
                viewModel.setProfileError("Create or select a profile in Settings.");
            } else {
                display(replacement);
            }
        } catch (IOException e) {
            viewModel.setProfileError("Couldn't delete the current profile.");
        }
    }

    private void display(PlayerProfile profile) {
        viewModel.setProfile(profile);
        statsController.viewStats(profile.getId());
    }

    public void switchToCustomizeView() {
        settingsPresenter.switchToCustomizeView();
    }

    public void switchToMainMenuView() {
        settingsPresenter.switchToMainMenuView();
    }
}
