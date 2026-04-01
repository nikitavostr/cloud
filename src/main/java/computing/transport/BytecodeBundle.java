package computing.transport;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

public class BytecodeBundle {

    public static byte[] bundle(Class<?>... classes) throws IOException {
        Manifest mf = new Manifest();
        mf.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        Set<String> written = new LinkedHashSet<>();

        try (JarOutputStream jar = new JarOutputStream(bos, mf)) {
            for (Class<?> clz : classes) {
                writeClass(clz, jar, written);
            }
        }

        return bos.toByteArray();
    }

    private static void writeClass(Class<?> clz, JarOutputStream jar, Set<String> written) throws IOException {
        String path = clz.getName().replace('.', '/') + ".class";
        if (written.contains(path)) {
            return;
        }

        InputStream resource = clz.getClassLoader().getResourceAsStream(path);
        if (resource == null) {
            return;
        }

        try (resource) {
            jar.putNextEntry(new JarEntry(path));
            jar.write(resource.readAllBytes());
            jar.closeEntry();
            written.add(path);
        }
    }
}
