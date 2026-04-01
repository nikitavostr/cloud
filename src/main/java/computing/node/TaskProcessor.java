package computing.node;

import computing.coordinator.JobFragment;
import computing.coordinator.JobOutcome;

import java.util.ArrayList;
import java.util.List;

public class TaskProcessor {

    public JobOutcome<List<String>> process(JobFragment fragment) {
        try {
            List<String> values = fragment.getEncodedChunk() != null ? fragment.getEncodedChunk() : List.of();
            List<String> results = new ArrayList<>(values);
            return JobOutcome.success(fragment.getParentJobId(), fragment.getFragmentId(), results);
        } catch (Exception e) {
            return JobOutcome.failure(fragment.getParentJobId(), fragment.getFragmentId(), e.getMessage());
        }
    }
}
