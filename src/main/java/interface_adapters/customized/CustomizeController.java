package interface_adapters.customized;

public final class CustomizeController {
    private final CustomizePresenter presenter;

    public CustomizeController(CustomizePresenter presenter) {
        this.presenter = presenter;
    }

    public void selectCardBack(CustomizeViewModel.CardBack choice) {
        presenter.presentCardBack(choice);
    }

    public void selectTable(CustomizeViewModel.Table choice) {
        presenter.presentTable(choice);
    }

    public void returnToSettings() {
        presenter.returnToSettings();
    }
}
