package main.view;

import java.awt.BorderLayout;
import java.util.concurrent.CompletableFuture;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import main.interface_adapters.view_stats.ViewStatsController;
import main.interface_adapters.view_stats.ViewStatsPresenter;
import use_case.view_stats.GameHistoryGateway;
import use_case.view_stats.ViewStatsInteractor;

public class ViewStatsPanel extends JPanel {
    public ViewStatsPanel(GameHistoryGateway history, String playerId) {
        super(new BorderLayout(8, 8));
        JLabel result = new JLabel("Click My Statistics to see your results.");
        JButton button = new JButton("My Statistics");
        ViewStatsPresenter presenter = new ViewStatsPresenter(message -> {
            if (SwingUtilities.isEventDispatchThread()) {
                result.setText(message);
            } else {
                SwingUtilities.invokeLater(() -> result.setText(message));
            }
        });
        ViewStatsController controller =
                new ViewStatsController(new ViewStatsInteractor(history, presenter));

        button.addActionListener(event -> {
            button.setEnabled(false);
            CompletableFuture.runAsync(() -> controller.viewStats(playerId))
                    .whenCompleteAsync((unused, error) -> {
                        if (error != null) {
                            presenter.presentHistoryUnavailable();
                        }
                        button.setEnabled(true);
                    }, SwingUtilities::invokeLater);
        });
        add(button, BorderLayout.NORTH);
        add(result, BorderLayout.CENTER);
    }
}
