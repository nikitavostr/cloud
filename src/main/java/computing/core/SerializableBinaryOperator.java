package computing.core;

import java.io.Serializable;

/**
 * Сериализуемый аналог {@link java.util.function.BinaryOperator}.
 * Необходим для передачи лямбд reduce-операций на удалённые узлы.
 */
@FunctionalInterface
public interface SerializableBinaryOperator<T> extends Serializable {
    T apply(T a, T b);
}
