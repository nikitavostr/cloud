package computing.transport;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public class DynamicClassResolver extends URLClassLoader {

    public DynamicClassResolver(ClassLoader parent) {
        super(new URL[0], parent);
    }

    public void loadJarFromBytes(byte[] rawJar) throws Exception {
        Path tmp = Files.createTempFile("cg-fragment-", ".jar");
        Files.write(tmp, rawJar);
        tmp.toFile().deleteOnExit();
        addURL(tmp.toUri().toURL());
    }
}
