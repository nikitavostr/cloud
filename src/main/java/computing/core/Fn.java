package computing.core;

import java.io.Serializable;

@FunctionalInterface
public interface Fn<R extends Serializable> extends Executable<Args, R> {
}
