package computing.core;

import java.io.Serializable;

/**
 * Сериализуемый аналог {@link java.util.function.Predicate}.
 * Необходим для передачи лямбд filter-операций на удалённые узлы.
 */
@FunctionalInterface
public interface SerializablePredicate<T> extends Serializable {
    boolean test(T t);
}
