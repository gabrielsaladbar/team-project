
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import data_access.FileGameHistoryGateway;
import data_access.OanorHandOddsGateway;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;
import data_access.FilePlayerProfileGateway;
import data_access.InMemoryGameDataAccessObject;

import interface_adapters.game.GameController;
import interface_adapters.customized.CustomizeController;
import interface_adapters.customized.CustomizePresenter;
import interface_adapters.customized.CustomizeViewModel;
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
import use_case.ProfileGameSession;
import use_case.customize.CustomizeInteractor;
import use_case.profile.LocalProfileSession;
import use_case.bot.OddsBotStrategy;
import use_case.bot.WinChanceEstimator;
import use_case.player_action.PlayerActionInteractor;
import use_case.start_hand.StartHandInteractor;
import use_case.view_stats.ViewStatsInteractor;


public class PokerBuilder {
    private final JPanel cardPanel = new JPanel();
    private final CustomizeViewModel customizeViewModel = new CustomizeViewModel();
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
    private final List<String> availableNames = loadNames();
    private final SettingsViewModel settingsViewModel = new SettingsViewModel(availableNames.isEmpty()
            ? "Player" : availableNames.get(ThreadLocalRandom.current().nextInt(availableNames.size())));
    private final FilePlayerProfileGateway profiles;
    private final OanorHandOddsGateway decisionOdds = new OanorHandOddsGateway();
    private final ExecutorService oddsWorker = Executors.newSingleThreadExecutor(task -> {
        Thread worker = new Thread(task, "profile-decision-odds");
        worker.setDaemon(true);
        return worker;
    });
    private final LocalProfileSession profileSelection;


    public PokerBuilder() {
        this(Path.of(System.getProperty("user.home"), "poker-stats", "profiles"), Path.of("game-history.csv"));
    }

    PokerBuilder(Path profileDirectory, Path legacyHistory) {
        cardPanel.setLayout(cardLayout);
        profiles = new FilePlayerProfileGateway(profileDirectory, new FileGameHistoryGateway(legacyHistory));
        // The original lobby's starting stack at its default small blind of 10.
        profileSelection = new LocalProfileSession(profiles, SettingsViewModel.USER_PFP, 5600);
    }

    private static List<String> loadNames() {
        try (InputStream resource = PokerBuilder.class.getResourceAsStream("/names.txt")) {
            if (resource != null) {
                return new String(resource.readAllBytes(), StandardCharsets.UTF_8)
                        .lines()
                        .map(String::strip)
                        .filter(name -> !name.isEmpty())
                        .distinct()
                        .collect(Collectors.toList());
            }
        } catch (IOException exception) {
            System.err.println("Could not read names.txt: " + exception.getMessage());
        }
        return List.of();
    }

    public PokerBuilder addMainMenuView() {
        // Creates new Main Menu View and sets it to display
        this.mainMenuViewModel = new MainMenuViewModel();
        this.mainMenuView = new MainMenuView(mainMenuViewModel);

        MainMenuPresenter mainMenuPresenter = new MainMenuPresenter(
                viewManagerModel, lobbyViewModel, settingsViewModel);
        MainMenuController mainMenuController = new MainMenuController(mainMenuPresenter);
        mainMenuView.setController(mainMenuController);

        viewManagerModel.addListener(() -> {
            if (MainMenuViewModel.VIEW_NAME.equals(viewManagerModel.getActiveView())) {
                try {
                    mainMenuView.setSavedProfilesAvailable(!profileSelection.listProfiles().isEmpty());
                } catch (IOException e) {
                    Logger.getLogger(PokerBuilder.class.getName()).warning("Could not check saved profiles: "
                            + e.getMessage());
                }
            }
        });
        cardPanel.add(mainMenuView, MainMenuViewModel.VIEW_NAME);
        return this;
    }

    public PokerBuilder addLobbyView() {
        this.lobbyViewModel = new LobbyViewModel();
        this.lobbyView = new LobbyView(lobbyViewModel);

        LobbyPresenter lobbyPresenter = new LobbyPresenter(viewManagerModel, lobbyViewModel,
                mainMenuViewModel, gameViewModel, settingsViewModel, availableNames);
        LobbyController lobbyController = new LobbyController(lobbyPresenter);
        lobbyView.setController(lobbyController);

        cardPanel.add(lobbyView, LobbyViewModel.VIEW_NAME);
        return this;
    }

    public PokerBuilder addGameView() {
        this.gameViewModel = new GameViewModel();
        this.gameView = new GameView(gameViewModel, customizeViewModel);

        GamePresenter gamePresenter = new GamePresenter(gameViewModel, settingsViewModel, viewManagerModel);
        InMemoryGameDataAccessObject gameDataAccess = new InMemoryGameDataAccessObject();
        // Bots ask the odds API for their win chance, or estimate it locally without a key.
        OddsBotStrategy botStrategy = new OddsBotStrategy(decisionOdds,
                new WinChanceEstimator(new Random()), new Random());
        StartHandInteractor startHandInteractor = new StartHandInteractor(gameDataAccess,
                gamePresenter, botStrategy, new Random());
        PlayerActionInteractor playerActionInteractor = new PlayerActionInteractor(gameDataAccess,
                gamePresenter, botStrategy);
        ProfileGameSession session = new ProfileGameSession(gameDataAccess, startHandInteractor,
                playerActionInteractor, profileSelection::current, (id, hand, time, result, chips) -> {
                    profiles.saveResult(id, hand, time, result, chips);
                    if (decisionOdds.isConfigured() && !result.getDecisions().isEmpty()) {
                        oddsWorker.execute(() -> labelHand(id, hand));
                    }
                }, gamePresenter::prepareFailView);
        GameController gameController = new GameController(session, session, gameViewModel, true);
        gameView.setController(gameController);
        gameView.playerChoice.setController(gameController);
        gameView.playerChoice.setExitToMenuAction(() -> {
            if (session.retryPendingSave()) {
                viewManagerModel.setActiveView(MainMenuViewModel.VIEW_NAME);
                viewManagerModel.notifyViewChanged();
            }
        });
        cardPanel.add(gameView, GameViewModel.VIEW_NAME);
        return this;
    }

    private void labelHand(String id, String hand) {
        try {
            profiles.fillMissingOdds(id, hand, decisionOdds);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException unavailable) {
            Logger.getLogger(PokerBuilder.class.getName()).warning("Decision odds pending: " + unavailable.getMessage());
        }
    }

    public PokerBuilder addSettingsView() {
        this.settingsView = new SettingsView(settingsViewModel);

        SettingsPresenter settingsPresenter = new SettingsPresenter(viewManagerModel,
                settingsViewModel, mainMenuViewModel);
        ViewStatsPresenter statsPresenter = new ViewStatsPresenter(
                settingsViewModel::setStatsMessage, settingsViewModel::setRecentHands);
        ViewStatsController statsController = new ViewStatsController(
                new ViewStatsInteractor(profiles, statsPresenter));
        SettingsController settingsController = new SettingsController(
                settingsPresenter, statsController, settingsViewModel, profileSelection);
        settingsView.setController(settingsController);

        cardPanel.add(settingsView, SettingsViewModel.VIEW_NAME);
        CustomizePresenter customizePresenter = new CustomizePresenter(customizeViewModel, viewManagerModel);
        CustomizeController customizeController = new CustomizeController(customizePresenter,
                new CustomizeInteractor(profileSelection, profiles, customizePresenter));
        settingsViewModel.addProfileListener(event -> customizeController.refreshUnlocks());
        viewManagerModel.addListener(() -> {
            String active = viewManagerModel.getActiveView();
            if (CustomizeViewModel.VIEW_NAME.equals(active) || MainMenuViewModel.VIEW_NAME.equals(active)) {
                customizeController.refreshUnlocks();
            }
        });
        cardPanel.add(new CustomizeView(customizeController, customizeViewModel), CustomizeViewModel.VIEW_NAME);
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
