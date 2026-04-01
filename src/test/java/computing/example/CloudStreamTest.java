package computing.example;

import computing.coordinator.Coordinator;
import computing.core.CloudStream;
import computing.node.ComputeNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

public class CloudStreamTest {

    private static Coordinator coordinator;
    private static final List<ComputeNode> nodes = new ArrayList<>();
    private static final int COORD_PORT = 9030;
    private static final int BASE_NODE_PORT = 9031;
    private static String url;

    @BeforeAll
    static void init() throws Exception {
        coordinator = new Coordinator(COORD_PORT);
        for (int i = 0; i < 3; i++) {
            ComputeNode n = new ComputeNode("localhost", COORD_PORT, "localhost", BASE_NODE_PORT + i, 2);
            n.startServer();
            n.launchResultForwarder();
            nodes.add(n);
        }

        Thread.sleep(1000);
        url = "http://localhost:" + COORD_PORT;
    }

    @AfterAll
    static void cleanup() {
        nodes.forEach(ComputeNode::stop);
        if (coordinator != null) coordinator.shutdown();
    }

    @Test
    void mapFilterReduce() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(new int[]{1, 2, 3, 4, 5, 6, 7, 8})
                .map(x -> x * 2)
                .filter(x -> x % 4 == 0)
                .reduce(Integer::sum)
                .execute();

        assertEquals(1, result.size());
        assertEquals(40, result.get(0));
    }

    @Test
    void mapOnly() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(new int[]{1, 2, 3})
                .map(x -> x * x)
                .execute();

        assertEquals(3, result.size());
        assertTrue(result.containsAll(List.of(1, 4, 9)));
    }

    @Test
    void filterOnly() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(IntStream.rangeClosed(1, 10).toArray())
                .filter(x -> x % 2 == 0)
                .execute();

        assertEquals(5, result.size());
        assertTrue(result.containsAll(List.of(2, 4, 6, 8, 10)));
    }

    @Test
    void reduceOnly() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(new int[]{1, 2, 3, 4, 5})
                .reduce(Integer::sum)
                .execute();

        assertEquals(1, result.size());
        assertEquals(15, result.get(0));
    }

    @Test
    void chainedMaps() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(new int[]{2, 3})
                .map(x -> x + 10)
                .map(x -> x * 3)
                .execute();

        assertEquals(2, result.size());
        assertTrue(result.containsAll(List.of(36, 39)));
    }

    @Test
    void filterThenMapThenReduce() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(IntStream.rangeClosed(1, 20).toArray())
                .filter(x -> x > 15)
                .map(x -> x - 10)
                .reduce(Math::max)
                .execute();

        assertEquals(1, result.size());
        assertEquals(10, result.get(0));
    }

    @Test
    void emptyAfterFilter() throws Exception {
        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(new int[]{1, 2, 3})
                .filter(x -> x > 100)
                .reduce(Integer::sum)
                .execute();

        assertTrue(result.isEmpty());
    }

    @Test
    void largeDataset() throws Exception {
        int[] data = IntStream.rangeClosed(1, 100).toArray();

        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(data)
                .map(x -> x * 2)
                .filter(x -> x % 6 == 0)
                .reduce(Integer::sum)
                .execute();

        int expected = IntStream.rangeClosed(1, 100)
                .map(x -> x * 2)
                .filter(x -> x % 6 == 0)
                .sum();

        assertEquals(1, result.size());
        assertEquals(expected, result.get(0));
    }

    @Test
    void streamDistributesAcrossNodes() throws Exception {
        int[] before = nodes.stream().mapToInt(ComputeNode::getProcessedFragments).toArray();

        List<Integer> result = CloudStream.<Integer>connect(url)
                .stream(IntStream.rangeClosed(1, 30).toArray())
                .map(x -> x * 10)
                .execute();

        Thread.sleep(500);

        assertEquals(30, result.size());

        System.out.println("=== Stream distribution across nodes ===");
        int totalNew = 0;
        int nodesUsed = 0;
        for (int i = 0; i < nodes.size(); i++) {
            int processed = nodes.get(i).getProcessedFragments() - before[i];
            totalNew += processed;
            if (processed > 0) nodesUsed++;
            System.out.println("  Node " + nodes.get(i).getNodeId() +
                    ": +" + processed + " fragment(s)");
        }

        assertEquals(3, totalNew, "Expected 3 fragments total (30 items / 10 per chunk)");

        assertTrue(nodesUsed > 1,
                "Fragments should be distributed to multiple nodes, but only " + nodesUsed + " was used");
    }
}
