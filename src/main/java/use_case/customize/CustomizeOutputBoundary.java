package use_case.customize;

public interface CustomizeOutputBoundary {
    void presentUnlocks(CustomizeOutputData progress);

    void presentUnlocksUnavailable(String reason);

    void presentSelectionRejected(String message);
}
