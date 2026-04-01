package computing.core;

import java.io.Serializable;

@FunctionalInterface
public interface Fn<R extends Serializable> extends Executable<Args, R> {

    @FunctionalInterface interface Of1<A, R extends Serializable> extends Serializable { R apply(A a); }
    @FunctionalInterface interface Of2<A, B, R extends Serializable> extends Serializable { R apply(A a, B b); }
    @FunctionalInterface interface Of3<A, B, C, R extends Serializable> extends Serializable { R apply(A a, B b, C c); }
    @FunctionalInterface interface Of4<A, B, C, D, R extends Serializable> extends Serializable { R apply(A a, B b, C c, D d); }
    @FunctionalInterface interface Of5<A, B, C, D, E, R extends Serializable> extends Serializable { R apply(A a, B b, C c, D d, E e); }
    @FunctionalInterface interface Of6<A, B, C, D, E, F, R extends Serializable> extends Serializable { R apply(A a, B b, C c, D d, E e, F f); }
    @FunctionalInterface interface Of7<A, B, C, D, E, F, G, R extends Serializable> extends Serializable { R apply(A a, B b, C c, D d, E e, F f, G g); }

    static <A, R extends Serializable> Fn<R> of(Of1<A, R> f) {
        return args -> f.apply(args.get(0));
    }

    static <A, B, R extends Serializable> Fn<R> of(Of2<A, B, R> f) {
        return args -> f.apply(args.get(0), args.get(1));
    }

    static <A, B, C, R extends Serializable> Fn<R> of(Of3<A, B, C, R> f) {
        return args -> f.apply(args.get(0), args.get(1), args.get(2));
    }

    static <A, B, C, D, R extends Serializable> Fn<R> of(Of4<A, B, C, D, R> f) {
        return args -> f.apply(args.get(0), args.get(1), args.get(2), args.get(3));
    }

    static <A, B, C, D, E, R extends Serializable> Fn<R> of(Of5<A, B, C, D, E, R> f) {
        return args -> f.apply(args.get(0), args.get(1), args.get(2), args.get(3), args.get(4));
    }

    static <A, B, C, D, E, F, R extends Serializable> Fn<R> of(Of6<A, B, C, D, E, F, R> f) {
        return args -> f.apply(args.get(0), args.get(1), args.get(2), args.get(3), args.get(4), args.get(5));
    }

    static <A, B, C, D, E, F, G, R extends Serializable> Fn<R> of(Of7<A, B, C, D, E, F, G, R> f) {
        return args -> f.apply(args.get(0), args.get(1), args.get(2), args.get(3), args.get(4), args.get(5), args.get(6));
    }
}
