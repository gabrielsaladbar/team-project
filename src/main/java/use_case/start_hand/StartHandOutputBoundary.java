package use_case.start_hand;

/**
 * Receives the result of starting a hand. Implemented by the presenter.
 */
public interface StartHandOutputBoundary {
    /**
     * Shows the table after the hand has been dealt.
     *
     * @param outputData the table after the bots before the human have acted
     */
    void prepareSuccessView(StartHandOutputData outputData);

    /**
     * Shows why the hand could not be started.
     *
     * @param errorMessage the message to show
     */
    void prepareFailView(String errorMessage);
}
