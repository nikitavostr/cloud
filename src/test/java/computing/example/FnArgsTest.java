package computing.example;

import computing.coordinator.Coordinator;
import computing.core.Args;
import computing.core.ComputeGrid;
import computing.core.Fn;
import computing.node.ComputeNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class FnArgsTest {

    private static Coordinator coordinator;
    private static final List<ComputeNode> nodes = new ArrayList<>();
    private static final int COORD_PORT = 9060;
    private static final int BASE_NODE_PORT = 9061;
    private static ComputeGrid grid;

    @BeforeAll
    static void init() throws Exception {
        coordinator = new Coordinator(COORD_PORT);

        for (int i = 0; i < 2; i++) {
            ComputeNode n = new ComputeNode("localhost", COORD_PORT, "localhost", BASE_NODE_PORT + i, 2);
            n.startServer();
            n.launchResultForwarder();
            nodes.add(n);
        }

        Thread.sleep(1000);
        grid = ComputeGrid.at("http://localhost:" + COORD_PORT);
    }

    @AfterAll
    static void cleanup() {
        nodes.forEach(ComputeNode::stop);
        if (coordinator != null) coordinator.shutdown();
    }

    @Test
    void twoParams_sum() throws Exception {
        Fn<Integer> sum = args -> args.intAt(0) + args.intAt(1);

        List<Integer> results = grid.submit(sum, List.of(
                Args.of(1, 2),
                Args.of(10, 20),
                Args.of(-5, 5)
        ));

        assertEquals(3, results.size());
        assertTrue(results.contains(3));
        assertTrue(results.contains(30));
        assertTrue(results.contains(0));
    }

    @Test
    void twoParams_stringConcat() throws Exception {
        Fn<String> concat = args -> args.strAt(0) + " " + args.strAt(1);

        List<String> results = grid.submit(concat, List.of(
                Args.of("hello", "world"),
                Args.of("foo", "bar")
        ));

        assertEquals(2, results.size());
        assertTrue(results.contains("hello world"));
        assertTrue(results.contains("foo bar"));
    }

    @Test
    void threeParams_mixedTypes() throws Exception {
        Fn<String> greet = args ->
                "Hello, " + args.strAt(0) + "! Age: " + args.intAt(1) + ", VIP: " + args.boolAt(2);

        List<String> results = grid.submit(greet, List.of(
                Args.of("Alice", 30, true),
                Args.of("Bob", 25, false)
        ));

        assertEquals(2, results.size());
        assertTrue(results.contains("Hello, Alice! Age: 30, VIP: true"));
        assertTrue(results.contains("Hello, Bob! Age: 25, VIP: false"));
    }

    @Test
    void threeParams_math() throws Exception {
        Fn<Double> linear = args -> args.doubleAt(0) * args.doubleAt(1) + args.doubleAt(2);

        List<Double> results = grid.submit(linear, List.of(
                Args.of(2.0, 3.0, 1.0),
                Args.of(0.5, 10.0, -2.0)
        ));

        assertEquals(2, results.size());
        assertTrue(results.contains(7.0));
        assertTrue(results.contains(3.0));
    }

    @Test
    void fourParams_weightedAvg() throws Exception {
        Fn<Double> weightedSum = args -> {
            double v1 = args.doubleAt(0), w1 = args.doubleAt(1);
            double v2 = args.doubleAt(2), w2 = args.doubleAt(3);
            return v1 * w1 + v2 * w2;
        };

        List<Double> results = grid.submit(weightedSum, List.of(
                Args.of(100.0, 0.7, 80.0, 0.3),
                Args.of(50.0, 0.5, 90.0, 0.5)
        ));

        assertEquals(2, results.size());
        assertEquals(94.0, results.get(results.indexOf(94.0)), 0.01);
        assertEquals(70.0, results.get(results.indexOf(70.0)), 0.01);
    }

    @Test
    void fiveParams_formatting() throws Exception {
        Fn<String> address = args -> String.format("%s %s, %s, %s %s",
                args.strAt(0), args.strAt(1), args.strAt(2), args.strAt(3), args.strAt(4));

        List<String> results = grid.submit(address, List.of(
                Args.of("John", "Doe", "New York", "NY", "10001"),
                Args.of("Jane", "Smith", "Los Angeles", "CA", "90001")
        ));

        assertEquals(2, results.size());
        assertTrue(results.contains("John Doe, New York, NY 10001"));
        assertTrue(results.contains("Jane Smith, Los Angeles, CA 90001"));
    }

    @Test
    void dynamicArgCount() throws Exception {
        Fn<Integer> sumAll = args -> {
            int total = 0;
            for (int i = 0; i < args.size(); i++) {
                total += args.intAt(i);
            }
            return total;
        };

        List<Integer> results = grid.submit(sumAll, List.of(
                Args.of(1, 2),
                Args.of(10, 20, 30),
                Args.of(1, 2, 3, 4, 5)
        ));

        assertEquals(3, results.size());
        assertTrue(results.contains(3));
        assertTrue(results.contains(60));
        assertTrue(results.contains(15));
    }

    @Test
    void customObjectsInArgs() throws Exception {
        Fn<Double> pricing = args -> {
            Product product = args.get(0);
            int qty = args.intAt(1);
            double discount = args.doubleAt(2);
            return product.price() * qty * (1.0 - discount);
        };

        List<Double> results = grid.submit(pricing, List.of(
                Args.of(new Product("SSD", 100.0, 1), 3, 0.1),
                Args.of(new Product("RAM", 50.0, 1), 4, 0.0)
        ));

        assertEquals(2, results.size());
        assertEquals(270.0, results.get(results.indexOf(270.0)), 0.01);
        assertEquals(200.0, results.get(results.indexOf(200.0)), 0.01);
    }

    @Test
    void returningCollectionFromFn() throws Exception {
        Fn<ArrayList<String>> replicator = args -> {
            String text = args.strAt(0);
            int count = args.intAt(1);
            ArrayList<String> result = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                result.add(text + "-" + i);
            }
            return result;
        };

        List<ArrayList<String>> results = grid.submit(replicator, List.of(
                Args.of("hello", 3),
                Args.of("world", 2)
        ));

        assertEquals(2, results.size());
        System.out.println("Replicated: " + results);

        assertTrue(results.stream().anyMatch(r -> r.size() == 3 && r.contains("hello-0")));
        assertTrue(results.stream().anyMatch(r -> r.size() == 2 && r.contains("world-1")));
    }

    @Test
    void customClassOnlyInArgs_notInLambda() throws Exception {
        Fn<String> describe = args -> args.get(0).toString();

        List<String> results = grid.submit(describe, List.of(
                Args.of(new Employee("Alice", "Engineering", 120000, List.of("Java", "K8s"))),
                Args.of(new Employee("Bob", "Marketing", 90000, List.of("SEO", "Analytics")))
        ));

        assertEquals(2, results.size());
        System.out.println("Employee descriptions: " + results);
        assertTrue(results.stream().anyMatch(s -> s.contains("Alice")));
        assertTrue(results.stream().anyMatch(s -> s.contains("Bob")));
    }

    @Test
    void multipleCustomClassesInArgs() throws Exception {
        Fn<String> matcher = args -> {
            Employee emp = args.get(0);
            ProjectTask task = args.get(1);
            long matching = task.requiredSkills().stream()
                    .filter(emp.skills()::contains)
                    .count();
            return emp.name() + " → " + task.title() + ": " + matching + "/" + task.requiredSkills().size();
        };

        List<String> results = grid.submit(matcher, List.of(
                Args.of(
                        new Employee("Alice", "Dev", 100000, List.of("Java", "Spring", "Docker")),
                        new ProjectTask("API Gateway", List.of("Java", "Docker", "K8s"), 8, 30)),
                Args.of(
                        new Employee("Bob", "Data", 110000, List.of("Python", "SQL", "Spark")),
                        new ProjectTask("ETL Pipeline", List.of("Python", "Spark", "Airflow"), 6, 20))
        ));

        assertEquals(2, results.size());
        System.out.println("Matching: " + results);
        assertTrue(results.stream().anyMatch(s -> s.contains("Alice") && s.contains("2/3")));
        assertTrue(results.stream().anyMatch(s -> s.contains("Bob") && s.contains("2/3")));
    }

    @Test
    void customClassAsResult() throws Exception {
        Fn<Product> productFactory = args -> new Product(
                args.strAt(0), args.doubleAt(1), args.intAt(2));

        List<Product> products = grid.submit(productFactory, List.of(
                Args.of("Laptop", 999.99, 5),
                Args.of("Mouse", 29.99, 100)
        ));

        assertEquals(2, products.size());
        System.out.println("Products: " + products);
        assertTrue(products.stream().anyMatch(p -> p.name().equals("Laptop") && p.quantity() == 5));
        assertTrue(products.stream().anyMatch(p -> p.name().equals("Mouse") && p.price() == 29.99));
    }

    @Test
    void nestedCollectionsInCustomArgs() throws Exception {
        Fn<Integer> skillCounter = args -> {
            Employee emp = args.get(0);
            return emp.skills().size() * emp.salary() / 10000;
        };

        List<Integer> results = grid.submit(skillCounter, List.of(
                Args.of(new Employee("Alice", "Dev", 120000, List.of("Java", "Go", "Rust"))),
                Args.of(new Employee("Bob", "QA", 80000, List.of("Selenium", "JUnit")))
        ));

        assertEquals(2, results.size());
        assertTrue(results.contains(36));
        assertTrue(results.contains(16));
    }
}
