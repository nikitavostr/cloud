package computing.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import computing.coordinator.JobFragment;
import computing.coordinator.JobOutcome;
import computing.core.Executable;
import computing.transport.DynamicClassResolver;
import computing.transport.FunctionSerializer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Serializable;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class ComputeNode {

    private final String coordHost;
    private final int coordPort;
    private final String selfHost;
    private final int selfPort;
    private final String nodeId;
    private final int threadCount;

    private final ObjectMapper json = new ObjectMapper();
    private final FunctionSerializer serializer = new FunctionSerializer();

    private final BlockingQueue<JobFragment> incoming = new LinkedBlockingQueue<>();
    private final BlockingQueue<JobOutcome<?>> outgoing = new LinkedBlockingQueue<>();
    private final AtomicInteger processedFragments = new AtomicInteger(0);

    private HttpServer httpServer;
    private ExecutorService pool;

    public ComputeNode(String coordHost, int coordPort, String selfHost, int selfPort, int threadCount) {
        this.coordHost = coordHost;
        this.coordPort = coordPort;
        this.selfHost = selfHost;
        this.selfPort = selfPort;
        this.nodeId = UUID.randomUUID().toString().substring(0, 10);
        this.threadCount = threadCount;
    }

    public boolean join() {
        try {
            URI uri = URI.create("http://" + coordHost + ":" + coordPort + "/join");
            HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");

            Map<String, Object> body = Map.of(
                    "nodeId", nodeId,
                    "address", selfHost,
                    "port", selfPort
            );

            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.writeValueAsBytes(body));
            }

            int code = conn.getResponseCode();
            if (code == 200) {
                System.out.println("[Node " + nodeId + "] Joined coordinator successfully");
                return true;
            }
            System.err.println("[Node " + nodeId + "] Failed to join, code=" + code);
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public JobOutcome<List<String>> execute(JobFragment fragment) {
        try {
            DynamicClassResolver resolver = new DynamicClassResolver(getClass().getClassLoader());

            if (fragment.getCodeArchive() != null && !fragment.getCodeArchive().isEmpty()) {
                byte[] jarData = Base64.getDecoder().decode(fragment.getCodeArchive());
                resolver.loadJarFromBytes(jarData);
            }

            byte[] fnData = Base64.getDecoder().decode(fragment.getFunctionData());
            Executable<Serializable, Serializable> fn =
                    (Executable<Serializable, Serializable>) serializer.fromBytes(fnData, resolver);

            List<String> results = new ArrayList<>();
            for (String encodedInput : fragment.getEncodedChunk()) {
                Serializable input = (Serializable) serializer.decodeValue(encodedInput, resolver);
                Serializable output = fn.run(input);
                results.add(serializer.encodeValue(output));
            }

            processedFragments.incrementAndGet();
            return JobOutcome.success(fragment.getParentJobId(), fragment.getFragmentId(), results);
        } catch (Exception e) {
            e.printStackTrace();
            return JobOutcome.failure(fragment.getParentJobId(), fragment.getFragmentId(), e.getMessage());
        }
    }

    public String getNodeId() { return nodeId; }

    public int getProcessedFragments() { return processedFragments.get(); }

    public void launchWorkers() {
        pool = Executors.newFixedThreadPool(threadCount);
        for (int i = 0; i < threadCount; i++) {
            pool.submit(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    try {
                        JobFragment frag = incoming.take();
                        JobOutcome<List<String>> result = execute(frag);
                        outgoing.put(result);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
        }
    }

    public void startServer() throws IOException {
        if (!join()) {
            throw new RuntimeException("Could not join coordinator");
        }

        launchWorkers();

        httpServer = HttpServer.create(new InetSocketAddress(selfPort), 0);
        httpServer.createContext("/compute", new ComputeHandler());
        httpServer.setExecutor(Executors.newCachedThreadPool());
        httpServer.start();
        System.out.println("[Node " + nodeId + "] Listening on port " + selfPort);
    }

    public void stop() {
        if (httpServer != null) httpServer.stop(0);
        if (pool != null) pool.shutdownNow();
    }

    public void launchResultForwarder() {
        Thread t = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    JobOutcome<?> outcome = outgoing.take();
                    forwardToCoordinator(outcome);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }, "result-fwd");
        t.setDaemon(true);
        t.start();
    }

    private void forwardToCoordinator(JobOutcome<?> outcome) {
        try {
            URI uri = URI.create("http://" + coordHost + ":" + coordPort + "/status");
            HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");

            byte[] body = json.writeValueAsBytes(outcome);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
            }

            int code = conn.getResponseCode();
            if (code != 200) {
                System.err.println("[Node " + nodeId + "] Coordinator returned " + code + " for result");
            } else {
                System.out.println("[Node " + nodeId + "] Result forwarded: fragment=" +
                        outcome.getFragmentId() + " job=" + outcome.getJobId());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private class ComputeHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                ex.sendResponseHeaders(405, -1);
                return;
            }
            try {
                JobFragment frag = json.readValue(ex.getRequestBody().readAllBytes(), JobFragment.class);
                incoming.add(frag);

                respond(ex, 202, Map.of("status", "accepted", "fragmentId", frag.getFragmentId()));
                System.out.println("[Node " + nodeId + "] Fragment received: " + frag.getFragmentId());
            } catch (Exception e) {
                e.printStackTrace();
                respond(ex, 500, Map.of("status", "error", "error", e.getMessage()));
            }
        }
    }

    private void respond(HttpExchange ex, int code, Map<String, Object> data) throws IOException {
        byte[] bytes = json.writeValueAsBytes(data);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    public static void main(String[] args) throws IOException {
        ComputeNode node = new ComputeNode("localhost", 9001, "localhost", 9002, 4);
        node.startServer();
        node.launchWorkers();
        node.launchResultForwarder();
    }
}
