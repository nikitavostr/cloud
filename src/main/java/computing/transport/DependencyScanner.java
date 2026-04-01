package computing.transport;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.LinkedHashSet;
import java.util.Set;

public final class DependencyScanner {

    private DependencyScanner() {}

    public static Set<Class<?>> scan(Object obj) throws IOException {
        Set<Class<?>> discovered = new LinkedHashSet<>();

        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        ObjectOutputStream oos = new ObjectOutputStream(buf) {
            @Override
            protected void annotateClass(Class<?> cl) throws IOException {
                register(cl, discovered);
                super.annotateClass(cl);
            }

            @Override
            protected void annotateProxyClass(Class<?> cl) throws IOException {
                register(cl, discovered);
                super.annotateProxyClass(cl);
            }
        };

        oos.writeObject(obj);
        oos.close();

        return discovered;
    }

    private static void register(Class<?> cl, Set<Class<?>> target) {
        if (cl == null || cl.isArray() || cl.isPrimitive()) return;

        String name = cl.getName();

        if (name.startsWith("java.") || name.startsWith("javax.") ||
            name.startsWith("sun.")  || name.startsWith("jdk.")   ||
            name.startsWith("com.sun.")) {
            return;
        }

        target.add(cl);
    }
}
