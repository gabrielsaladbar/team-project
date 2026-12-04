
import javax.swing.*;
import java.awt.*;
import java.net.URL;
import java.nio.file.Path;
import java.util.Random;

import data_access.FileGameHistoryGateway;
import data_access.InMemoryGameDataAccessObject;
import entity.SimpleBotStrategy;

import interface_adapters.game.GameController;
import interface_adapters.game.GamePresenter;
import interface_adapters.game.GameViewModel;
import interface_adapters.ViewManagerModel;
import interface_adapters.lobby.LobbyController;
import interface_adapters.lobby.LobbyPresenter;
import interface_adapters.lobby.LobbyViewModel;
import interface_adapters.main_menu.MainMenuController;
import interface_adapters.main_menu.MainMenuPresenter;
import interface_adapters.main_menu.MainMenuViewModel;
import interface_adapters.settings.SettingsController;
import interface_adapters.settings.SettingsPresenter;
import interface_adapters.settings.SettingsViewModel;
import interface_adapters.view_stats.ViewStatsController;
import interface_adapters.view_stats.ViewStatsPresenter;
import view.*;
import use_case.player_action.PlayerActionInteractor;
import use_case.start_hand.StartHandInteractor;
import use_case.view_stats.ViewStatsInteractor;


public class PokerBuilder {
    private final JPanel cardPanel = new JPanel();
    private final CardLayout cardLayout = new CardLayout();

    private final ViewManagerModel viewManagerModel = new ViewManagerModel();
    private final ViewManager viewManager = new ViewManager(cardPanel, cardLayout, viewManagerModel);

    private MainMenuView mainMenuView;
    private MainMenuViewModel mainMenuViewModel;

    private LobbyView lobbyView;
    private LobbyViewModel lobbyViewModel;

    private GameView gameView;
    private GameViewModel gameViewModel;

    private SettingsView settingsView;
    private SettingsViewModel settingsViewModel;


    public PokerBuilder() {cardPanel.setLayout(cardLayout);}

    public PokerBuilder addMainMenuView() {
        // Creates new Main Menu View and sets it to display
        this.mainMenuViewModel = new MainMenuViewModel();
        this.mainMenuView = new MainMenuView(mainMenuViewModel);

        MainMenuPresenter mainMenuPresenter = new MainMenuPresenter(
                viewManagerModel, lobbyViewModel, settingsViewModel);
        MainMenuController mainMenuController = new MainMenuController(mainMenuPresenter);
        mainMenuView.setController(mainMenuController);

        cardPanel.add(mainMenuView, MainMenuViewModel.VIEW_NAME);
        return this;
    }

    public PokerBuilder addLobbyView() {
        this.lobbyViewModel = new LobbyViewModel();
        this.lobbyView = new LobbyView(lobbyViewModel);

        LobbyPresenter lobbyPresenter = new LobbyPresenter(viewManagerModel, lobbyViewModel,
                mainMenuViewModel, gameViewModel, settingsViewModel);
        LobbyController lobbyController = new LobbyController(lobbyPresenter);
        lobbyView.setController(lobbyController);

        cardPanel.add(lobbyView, LobbyViewModel.VIEW_NAME);
        return this;
    }

    public PokerBuilder addGameView() {
        this.gameViewModel = new GameViewModel();
        this.gameView = new GameView(gameViewModel);

        GamePresenter gamePresenter = new GamePresenter(gameViewModel, settingsViewModel, viewManagerModel);
        InMemoryGameDataAccessObject gameDataAccess = new InMemoryGameDataAccessObject();
        SimpleBotStrategy botStrategy = new SimpleBotStrategy(new Random());
        StartHandInteractor startHandInteractor = new StartHandInteractor(gameDataAccess,
                gamePresenter, botStrategy, new Random());
        PlayerActionInteractor playerActionInteractor = new PlayerActionInteractor(gameDataAccess,
                gamePresenter, botStrategy);
        GameController gameController = new GameController(startHandInteractor,
                playerActionInteractor, gameViewModel);
        gameView.setController(gameController);
        gameView.playerChoice.setController(gameController);
        gameView.playerChoice.setExitToMenuAction(() -> {
            viewManagerModel.setActiveView(MainMenuViewModel.VIEW_NAME);
            viewManagerModel.notifyViewChanged();
        });
        cardPanel.add(gameView, GameViewModel.VIEW_NAME);
        return this;
    }

    public PokerBuilder addSettingsView() {
        this.settingsViewModel = new SettingsViewModel();
        this.settingsView = new SettingsView(settingsViewModel);

        SettingsPresenter settingsPresenter = new SettingsPresenter(viewManagerModel,
                settingsViewModel, mainMenuViewModel);
        FileGameHistoryGateway history = new FileGameHistoryGateway(Path.of("game-history.csv"));
        ViewStatsPresenter statsPresenter = new ViewStatsPresenter(settingsViewModel::setStatsMessage);
        ViewStatsController statsController = new ViewStatsController(
                new ViewStatsInteractor(history, statsPresenter));
        SettingsController settingsController = new SettingsController(
                settingsPresenter, statsController, "player-1");
        settingsView.setController(settingsController);

        cardPanel.add(settingsView, SettingsViewModel.VIEW_NAME);
        return this;
    }

    public JFrame build() {
        //Creates frame
        final JFrame application = new JFrame("Poker");
        application.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        application.setUndecorated(true);
        application.setExtendedState(JFrame.MAXIMIZED_BOTH);

        //Tells JSwing to display the main menu
        viewManagerModel.setActiveView(MainMenuViewModel.VIEW_NAME);
        viewManagerModel.notifyViewChanged();

        application.add(cardPanel);
        URL iconUrl = getClass().getResource("/PokerLogo.png");
        if (iconUrl != null) {
            ImageIcon icon = new ImageIcon(iconUrl);
            application.setIconImage(icon.getImage());
        }


        return application;
    }
}
