package computing.example;

import java.io.Serializable;
import java.util.List;

public record Employee(String name, String department, int salary, List<String> skills) implements Serializable {}
