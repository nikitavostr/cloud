package computing.coordinator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Собирает результаты фрагментов в единый итог.
 * Результаты хранятся как List&lt;String&gt; (Base64-закодированные объекты).
 */
public class ResultCollector {

    private final String jobId;
    private final Map<String, FragmentState> fragments = new ConcurrentHashMap<>();
    private final AtomicInteger outstanding;

    public ResultCollector(String jobId, List<JobFragment> parts) {
        this.jobId = jobId;
        this.outstanding = new AtomicInteger(parts.size());
        for (JobFragment f : parts) {
            fragments.put(f.getFragmentId(), new FragmentState(f));
        }
    }

    public synchronized void recordSuccess(String fragmentId, List<String> output) {
        FragmentState fs = fragments.get(fragmentId);
        if (fs != null && fs.status() == FragmentStatus.WAITING) {
            fs.setCompleted(output);
            outstanding.decrementAndGet();
        }
    }

    public synchronized void recordFailure(String fragmentId, String errorMsg) {
        FragmentState fs = fragments.get(fragmentId);
        if (fs != null && fs.status() == FragmentStatus.WAITING) {
            fs.setFailed(errorMsg);
            outstanding.decrementAndGet();
        }
    }

    public boolean allDone() {
        return outstanding.get() <= 0;
    }

    public JobOutcome<List<String>> merge() {
        List<String> merged = new ArrayList<>();
        for (FragmentState fs : fragments.values()) {
            if (fs.status() == FragmentStatus.FAILED) {
                return JobOutcome.failure(jobId, "", fs.errorMessage());
            }
            if (fs.output() != null) {
                merged.addAll(fs.output());
            }
        }
        return JobOutcome.success(jobId, "", merged);
    }
}
