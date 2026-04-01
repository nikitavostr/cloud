package computing.coordinator;

import java.util.List;

/**
 * Отслеживает состояние одного фрагмента: ожидание, успех или ошибка.
 * Результат хранится как List&lt;String&gt; (Base64-закодированные объекты).
 */
public class FragmentState {

    private final JobFragment fragment;
    private FragmentStatus status;
    private List<String> output;
    private String errorMessage;

    public FragmentState(JobFragment fragment) {
        this.fragment = fragment;
        this.status = FragmentStatus.WAITING;
    }

    public JobFragment fragment()       { return fragment; }
    public FragmentStatus status()      { return status; }
    public List<String> output()        { return output; }
    public String errorMessage()        { return errorMessage; }

    public void setCompleted(List<String> output) {
        this.status = FragmentStatus.FINISHED;
        this.output = output;
    }

    public void setFailed(String msg) {
        this.status = FragmentStatus.FAILED;
        this.errorMessage = msg;
    }
}
