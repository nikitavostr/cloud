package computing.transport;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.util.Base64;

public class FunctionSerializer {

    public byte[] toBytes(Object obj) throws IOException {
        try (ByteArrayOutputStream buffer = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(buffer)) {
            oos.writeObject(obj);
            oos.flush();
            return buffer.toByteArray();
        }
    }

    public Object fromBytes(byte[] data, ClassLoader loader) throws IOException, ClassNotFoundException {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(data);
             ObjectInputStream ois = new CustomObjectInputStream(bis, loader)) {
            return ois.readObject();
        }
    }

    /** Сериализует объект и кодирует в Base64 строку. */
    public String encodeValue(Object value) throws IOException {
        return Base64.getEncoder().encodeToString(toBytes(value));
    }

    /** Декодирует Base64 строку и десериализует объект. */
    public Object decodeValue(String encoded, ClassLoader loader) throws Exception {
        return fromBytes(Base64.getDecoder().decode(encoded), loader);
    }

    private static class CustomObjectInputStream extends ObjectInputStream {
        private final ClassLoader classLoader;

        CustomObjectInputStream(InputStream in, ClassLoader classLoader) throws IOException {
            super(in);
            this.classLoader = classLoader;
        }

        @Override
        protected Class<?> resolveClass(ObjectStreamClass desc) throws IOException, ClassNotFoundException {
            try {
                return Class.forName(desc.getName(), false, classLoader);
            } catch (ClassNotFoundException e) {
                return super.resolveClass(desc);
            }
        }
    }
}
