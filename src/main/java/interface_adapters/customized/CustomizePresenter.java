package interface_adapters.customized;

import interface_adapters.ViewManagerModel;
import interface_adapters.settings.SettingsViewModel;
import use_case.customize.CustomizeOutputBoundary;
import use_case.customize.CustomizeOutputData;
import java.util.logging.Logger;

public final class CustomizePresenter implements CustomizeOutputBoundary {
    private final CustomizeViewModel model;
    private final ViewManagerModel navigation;

    public CustomizePresenter(CustomizeViewModel model, ViewManagerModel navigation) {
        this.model = model;
        this.navigation = navigation;
    }

    @Override
    public void presentUnlocks(CustomizeOutputData progress) {
        model.setProgress(progress);
        model.setMessage(progress.hasProfile() ? "" : "Select a profile in Settings to save your appearance.");
    }

    @Override
    public void presentUnlocksUnavailable(String reason) {
        model.setProgress(CustomizeOutputData.NO_PROFILE);
        model.setMessage("Could not load your saved appearance.");
        Logger.getLogger(CustomizePresenter.class.getName()).warning("Could not load customization progress: " + reason);
    }

    @Override
    public void presentSelectionRejected(String message) {
        model.setMessage(message);
        model.notifyAppearanceState();
    }

    public void returnToSettings() {
        navigation.setActiveView(SettingsViewModel.VIEW_NAME);
        navigation.notifyViewChanged();
    }
}
