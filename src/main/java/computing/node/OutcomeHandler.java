package computing.node;

import computing.coordinator.JobOutcome;

public interface OutcomeHandler<T> {
    void handle(JobOutcome<T> outcome);
}
