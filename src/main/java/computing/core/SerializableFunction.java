package computing.core;

import java.io.Serializable;

/**
 * Сериализуемый аналог {@link java.util.function.Function}.
 * Необходим для передачи лямбд map-операций на удалённые узлы.
 */
@FunctionalInterface
public interface SerializableFunction<T, R> extends Serializable {
    R apply(T t);
}
