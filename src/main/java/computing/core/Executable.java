package computing.core;

import java.io.Serializable;

@FunctionalInterface
public interface Executable<T extends Serializable, R extends Serializable> extends Serializable {
    R run(T input);
}
