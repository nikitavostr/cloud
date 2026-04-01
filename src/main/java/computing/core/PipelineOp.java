package computing.core;

import java.io.Serializable;

public abstract class PipelineOp implements Serializable {

    public abstract Integer apply(Integer value);

    public static PipelineOp map(SerializableFunction<Integer, Integer> fn) {
        return new MapOp(fn);
    }

    public static PipelineOp filter(SerializablePredicate<Integer> predicate) {
        return new FilterOp(predicate);
    }

    private static class MapOp extends PipelineOp {
        private final SerializableFunction<Integer, Integer> fn;

        MapOp(SerializableFunction<Integer, Integer> fn) {
            this.fn = fn;
        }

        @Override
        public Integer apply(Integer value) {
            return fn.apply(value);
        }
    }

    private static class FilterOp extends PipelineOp {
        private final SerializablePredicate<Integer> predicate;

        FilterOp(SerializablePredicate<Integer> predicate) {
            this.predicate = predicate;
        }

        @Override
        public Integer apply(Integer value) {
            return predicate.test(value) ? value : null;
        }
    }
}
