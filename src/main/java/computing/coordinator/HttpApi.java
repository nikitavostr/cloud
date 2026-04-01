package computing.coordinator;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;

/**
 * HTTP-интерфейс координатора.
 *   POST /submit   — приём задачи от клиента
 *   POST /join     — регистрация вычислительного узла
 *   GET  /status/X — опрос статуса задачи
 *   POST /status   — приём результата от узла
 */
public class HttpApi implements Runnable {

    private final BlockingQueue<ComputeJob> jobQueue;
    private final ConcurrentHashMap<String, NodeInfo> nodes;
    private final ConcurrentHashMap<String, JobOutcome<List<String>>> outcomes;
    private final ConcurrentHashMap<String, ResultCollector> collectors;
    private final int listenPort;
    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;

    public HttpApi(BlockingQueue<ComputeJob> jobQueue,
                   ConcurrentHashMap<String, NodeInfo> nodes,
                   ConcurrentHashMap<String, JobOutcome<List<String>>> outcomes,
                   ConcurrentHashMap<String, ResultCollector> collectors,
                   int listenPort) {
        this.jobQueue = jobQueue;
        this.nodes = nodes;
        this.outcomes = outcomes;
        this.collectors = collectors;
        this.listenPort = listenPort;
    }

    @Override
    public void run() {
        try {
            server = HttpServer.create(new InetSocketAddress(listenPort), 0);
            server.createContext("/submit", new SubmitHandler());
            server.createContext("/join", new JoinHandler());
            server.createContext("/status", new StatusHandler());
            server.setExecutor(null);
            server.start();
            System.out.println("[Coordinator] Listening on port " + listenPort);
        } catch (IOException e) {
            throw new RuntimeException("Failed to start coordinator HTTP server", e);
        }
    }

    public void halt() {
        if (server != null) server.stop(0);
    }

    private class JoinHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!assertPost(ex)) return;

            JsonNode body = json.readTree(ex.getRequestBody().readAllBytes());
            String id = body.path("nodeId").asText();
            String addr = body.path("address").asText();
            int port = body.path("port").asInt();

            nodes.put(id, new NodeInfo(id, addr, port));
            System.out.println("[Coordinator] Node joined: " + id);

            respond(ex, 200, Map.of("status", "ok", "nodeId", id));
        }
    }

    private class SubmitHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!assertPost(ex)) return;

            try {
                JsonNode body = json.readTree(ex.getRequestBody().readAllBytes());
                String functionData = body.path("functionData").asText();
                String codeArchive = body.path("codeArchive").asText();
                String replyTo = body.path("replyTo").asText();

                List<String> encodedInputs = new ArrayList<>();
                for (JsonNode n : body.path("encodedInputs")) {
                    encodedInputs.add(n.asText());
                }

                ComputeJob job = new ComputeJob(functionData, codeArchive, encodedInputs, replyTo);
                jobQueue.put(job);

                respond(ex, 200, Map.of("status", "accepted", "jobId", job.getJobId()));
            } catch (Exception e) {
                e.printStackTrace();
                respond(ex, 500, Map.of("status", "error", "error", e.getMessage()));
            }
        }
    }

    private class StatusHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            switch (ex.getRequestMethod()) {
                case "GET" -> handleGetStatus(ex);
                case "POST" -> handlePostResult(ex);
                default -> ex.sendResponseHeaders(405, -1);
            }
        }

        private void handleGetStatus(HttpExchange ex) throws IOException {
            String path = ex.getRequestURI().getPath();
            String prefix = "/status/";
            if (!path.startsWith(prefix) || path.length() <= prefix.length()) {
                respond(ex, 400, Map.of("status", "error", "error", "missing jobId"));
                return;
            }

            String jobId = path.substring(prefix.length());
            JobOutcome<List<String>> outcome = outcomes.get(jobId);

            if (outcome == null) {
                respond(ex, 202, Map.of("status", "in_progress"));
                return;
            }

            if (outcome.succeeded()) {
                respond(ex, 200, Map.of("status", "completed", "jobId", jobId, "result", outcome.getResult()));
            } else {
                respond(ex, 200, Map.of("status", "failed", "jobId", jobId, "error", outcome.getError()));
            }
        }

        private void handlePostResult(HttpExchange ex) throws IOException {
            try {
                JobOutcome<List<String>> nodeOutcome =
                        json.readValue(ex.getRequestBody().readAllBytes(),
                                new TypeReference<JobOutcome<List<String>>>() {});

                String jobId = nodeOutcome.getJobId();
                ResultCollector collector = collectors.get(jobId);

                if (collector == null) {
                    respond(ex, 404, Map.of("status", "error", "error", "unknown jobId"));
                    return;
                }

                String fragId = nodeOutcome.getFragmentId();
                if (nodeOutcome.succeeded()) {
                    collector.recordSuccess(fragId, nodeOutcome.getResult());
                } else {
                    collector.recordFailure(fragId, nodeOutcome.getError());
                }

                if (collector.allDone()) {
                    outcomes.put(jobId, collector.merge());
                    collectors.remove(jobId);
                }

                respond(ex, 200, Map.of("status", "ok"));
            } catch (Exception e) {
                e.printStackTrace();
                respond(ex, 500, Map.of("status", "error", "error", e.getMessage()));
            }
        }
    }

    private boolean assertPost(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            ex.sendResponseHeaders(405, -1);
            return false;
        }
        return true;
    }

    private void respond(HttpExchange ex, int code, Map<String, Object> data) throws IOException {
        byte[] bytes = json.writeValueAsBytes(data);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
