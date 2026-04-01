package computing.coordinator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.Serializable;

@JsonIgnoreProperties(ignoreUnknown = true)
public class JobOutcome<T> implements Serializable {

    private String jobId;
    private String fragmentId;
    private T result;
    private String error;

    public JobOutcome() {}

    public JobOutcome(String jobId, String fragmentId, T result, String error) {
        this.jobId = jobId;
        this.fragmentId = fragmentId;
        this.result = result;
        this.error = error;
    }

    public static <T> JobOutcome<T> success(String jobId, String fragmentId, T result) {
        return new JobOutcome<>(jobId, fragmentId, result, null);
    }

    public static <T> JobOutcome<T> failure(String jobId, String fragmentId, String error) {
        return new JobOutcome<>(jobId, fragmentId, null, error);
    }

    public String getJobId()         { return jobId; }
    public void setJobId(String v)   { this.jobId = v; }

    public String getFragmentId()         { return fragmentId; }
    public void setFragmentId(String v)   { this.fragmentId = v; }

    public T getResult()         { return result; }
    public void setResult(T v)   { this.result = v; }

    public String getError()         { return error; }
    public void setError(String v)   { this.error = v; }

    public boolean succeeded() {
        return error == null;
    }
}
