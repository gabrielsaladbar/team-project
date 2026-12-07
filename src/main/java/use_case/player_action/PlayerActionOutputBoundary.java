package use_case.player_action;

/**
 * Receives the result of the human's move. Implemented by the presenter.
 */
public interface PlayerActionOutputBoundary {
    /**
     * Shows the table after the human's move and the bot moves that followed.
     *
     * @param outputData the new table state
     */
    void prepareSuccessView(PlayerActionOutputData outputData);

    /**
     * Shows why the move was not allowed.
     *
     * @param errorMessage the message to show
     */
    void prepareFailView(String errorMessage);
}
