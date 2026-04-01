package computing.core;

import java.io.Serializable;
import java.util.Arrays;
import java.util.List;

public final class Args implements Serializable {

    private final Object[] values;

    private Args(Object[] values) {
        this.values = values;
    }

    public static Args of(Object... values) {
        return new Args(values);
    }

    @SuppressWarnings("unchecked")
    public <T> T get(int index) {
        return (T) values[index];
    }

    public int size() {
        return values.length;
    }


    public int intAt(int i)       { return ((Number) values[i]).intValue(); }
    public long longAt(int i)     { return ((Number) values[i]).longValue(); }
    public double doubleAt(int i) { return ((Number) values[i]).doubleValue(); }
    public float floatAt(int i)   { return ((Number) values[i]).floatValue(); }
    public boolean boolAt(int i)  { return (boolean) values[i]; }
    public String strAt(int i)    { return (String) values[i]; }

    public List<Object> toList() {
        return Arrays.asList(values);
    }

    @Override
    public String toString() {
        return "Args" + Arrays.toString(values);
    }
}
