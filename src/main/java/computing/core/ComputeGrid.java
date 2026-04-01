package computing.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import computing.transport.BytecodeBundle;
import computing.transport.DependencyScanner;
import computing.transport.FunctionSerializer;

import java.io.Serializable;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ComputeGrid {

    private final String coordinatorAddress;
    private final HttpClient httpClient;
    private final ObjectMapper json;
    private final FunctionSerializer serializer;

    private ComputeGrid(String coordinatorAddress) {
        this.coordinatorAddress = coordinatorAddress;
        this.httpClient = HttpClient.newHttpClient();
        this.json = new ObjectMapper();
        this.serializer = new FunctionSerializer();
    }

    public static ComputeGrid at(String address) {
        return new ComputeGrid(address);
    }

    /**
     * Отправляет функцию на удалённое выполнение.
     *
     * @param fn     функция (Args → R)
     * @param params список наборов аргументов (по одному вызову на каждый Args)
     * @param <R>    тип результата
     * @return список результатов
     */
    public <R extends Serializable> List<R> submit(Fn<R> fn, List<Args> params) throws Exception {
        Set<Class<?>> autoDetected = DependencyScanner.scan(fn);
        return doSubmit(fn, params, autoDetected);
    }

    @SuppressWarnings("unchecked")
    <R extends Serializable> List<R> doSubmit(
            Executable<Args, R> fn, List<Args> params, Set<Class<?>> extraDeps) throws Exception {

        byte[] fnBytes = serializer.toBytes(fn);

        Set<Class<?>> allClasses = new LinkedHashSet<>();
        allClasses.add(fn.getClass());
        allClasses.add(Executable.class);
        allClasses.add(Args.class);
        allClasses.add(Fn.class);
        allClasses.addAll(extraDeps);

        Set<Class<?>> scannedArgTypes = new LinkedHashSet<>();
        for (Args arg : params) {
            scannedArgTypes.addAll(DependencyScanner.scan(arg));
        }
        allClasses.addAll(scannedArgTypes);

        byte[] jarPayload = BytecodeBundle.bundle(allClasses.toArray(new Class<?>[0]));

        ObjectNode body = json.createObjectNode();
        body.put("functionData", java.util.Base64.getEncoder().encodeToString(fnBytes));
        body.put("codeArchive", java.util.Base64.getEncoder().encodeToString(jarPayload));
        body.put("replyTo", "");

        ArrayNode encodedInputs = body.putArray("encodedInputs");
        for (Args arg : params) {
            encodedInputs.add(serializer.encodeValue(arg));
        }

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(coordinatorAddress + "/submit"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        JsonNode respJson = json.readTree(resp.body());

        if (!"accepted".equals(respJson.path("status").asText())) {
            throw new RuntimeException("Job was rejected by coordinator");
        }

        String jobId = respJson.path("jobId").asText();

        // Poll for result
        while (true) {
            HttpRequest poll = HttpRequest.newBuilder()
                    .uri(URI.create(coordinatorAddress + "/status/" + jobId))
                    .GET()
                    .build();

            HttpResponse<String> pollResp = httpClient.send(poll, HttpResponse.BodyHandlers.ofString());
            JsonNode node = json.readTree(pollResp.body());
            String state = node.path("status").asText();

            switch (state) {
                case "completed" -> {
                    List<R> results = new ArrayList<>();
                    for (JsonNode elem : node.path("result")) {
                        R val = (R) serializer.decodeValue(
                                elem.asText(),
                                Thread.currentThread().getContextClassLoader());
                        results.add(val);
                    }
                    return results;
                }
                case "failed" -> throw new RuntimeException(node.path("error").asText());
            }

            Thread.sleep(400);
        }
    }
}
