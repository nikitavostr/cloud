package computing.core;

import computing.transport.DependencyScanner;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class CloudStream<T> {

    static final int FILTERED_SENTINEL = Integer.MIN_VALUE;

    private final String coordinatorUrl;
    private int[] inputData;
    private final ArrayList<PipelineOp> operations = new ArrayList<>();
    private SerializableBinaryOperator<Integer> reducer;
    private boolean hasFilter = false;

    private CloudStream(String url) {
        this.coordinatorUrl = url;
    }

    @SuppressWarnings("unchecked")
    public static <T> CloudStream<T> connect(String url) {
        return new CloudStream<>(url);
    }

    public CloudStream<T> stream(int[] data) {
        this.inputData = data;
        return this;
    }

    public CloudStream<T> map(SerializableFunction<Integer, Integer> fn) {
        operations.add(PipelineOp.map(fn));
        return this;
    }

    public CloudStream<T> filter(SerializablePredicate<Integer> predicate) {
        operations.add(PipelineOp.filter(predicate));
        hasFilter = true;
        return this;
    }

    public CloudStream<T> reduce(SerializableBinaryOperator<Integer> op) {
        this.reducer = op;
        return this;
    }

    public List<Integer> execute() throws Exception {
        if (inputData == null || inputData.length == 0) {
            return List.of();
        }

        ArrayList<PipelineOp> pipeline = new ArrayList<>(operations);

        // Оборачиваем конвейер в Fn: каждый Args содержит одно число
        Fn<Integer> fn = (Args args) -> {
            Integer val = args.intAt(0);
            for (PipelineOp op : pipeline) {
                val = op.apply(val);
                if (val == null) return FILTERED_SENTINEL;
            }
            return val;
        };

        // Каждый элемент → Args.of(value)
        List<Args> params = new ArrayList<>(inputData.length);
        for (int v : inputData) {
            params.add(Args.of(v));
        }

        // Отправляем через ComputeGrid
        ComputeGrid grid = ComputeGrid.at(coordinatorUrl);
        Set<Class<?>> deps = DependencyScanner.scan(fn);
        List<Integer> results = grid.doSubmit(fn, params, deps);

        // Удаляем маркеры отфильтрованных элементов
        if (hasFilter) {
            results = results.stream()
                    .filter(v -> v != FILTERED_SENTINEL)
                    .collect(Collectors.toList());
        }

        // Агрегация на клиенте
        if (reducer != null) {
            Optional<Integer> reduced = results.stream().reduce(reducer::apply);
            return reduced.map(List::of).orElse(List.of());
        }

        return results;
    }
}
