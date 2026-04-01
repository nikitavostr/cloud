package computing.example;

import java.io.Serializable;

public record Product(String name, double price, int quantity) implements Serializable {}
