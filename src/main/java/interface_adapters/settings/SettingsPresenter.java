package interface_adapters.settings;

import interface_adapters.ViewManagerModel;
import interface_adapters.customized.CustomizeViewModel;
import interface_adapters.main_menu.MainMenuViewModel;

public class SettingsPresenter {

    private final ViewManagerModel viewManagerModel;
    private final SettingsViewModel settingsViewModel;
    private final MainMenuViewModel mainMenuViewModel;

    public SettingsPresenter(ViewManagerModel viewManagerModel, SettingsViewModel settingsViewModel,
    MainMenuViewModel mainMenuViewModel) {
        this.viewManagerModel = viewManagerModel;
        this.settingsViewModel = settingsViewModel;
        this.mainMenuViewModel = mainMenuViewModel;
    }

    public void switchToCustomizeView() {
        viewManagerModel.setActiveView(CustomizeViewModel.VIEW_NAME);
        viewManagerModel.notifyViewChanged();
    }

    public void switchToMainMenuView() {
        viewManagerModel.setActiveView(MainMenuViewModel.VIEW_NAME);
        viewManagerModel.notifyViewChanged();
    }
}
