package computing.coordinator;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Центральный координатор: принимает задачи, разбивает на фрагменты
 * и распределяет по вычислительным узлам (round-robin).
 */
public class Coordinator {

    private static final int FRAGMENT_SIZE = 10;

    private final BlockingQueue<ComputeJob> jobQueue;
    private final ConcurrentHashMap<String, NodeInfo> nodes;
    private final ConcurrentHashMap<String, JobOutcome<List<String>>> outcomes;
    private final ConcurrentHashMap<String, ResultCollector> collectors;
    private final HttpApi httpApi;
    private final FragmentDispatcher dispatcher;
    private final ExecutorService scheduler;
    private int roundRobinIdx = 0;

    public Coordinator(int port) {
        this.jobQueue = new LinkedBlockingQueue<>();
        this.nodes = new ConcurrentHashMap<>();
        this.outcomes = new ConcurrentHashMap<>();
        this.collectors = new ConcurrentHashMap<>();
        this.httpApi = new HttpApi(jobQueue, nodes, outcomes, collectors, port);
        this.dispatcher = new FragmentDispatcher();
        this.scheduler = Executors.newSingleThreadExecutor();

        new Thread(httpApi, "coord-http").start();
        scheduler.submit(this::schedulingLoop);
    }

    private List<JobFragment> split(ComputeJob job) {
        List<JobFragment> parts = new ArrayList<>();
        List<String> inputs = job.getEncodedInputs();

        for (int offset = 0; offset < inputs.size(); offset += FRAGMENT_SIZE) {
            int end = Math.min(offset + FRAGMENT_SIZE, inputs.size());
            List<String> slice = inputs.subList(offset, end);

            JobFragment frag = new JobFragment(job.getJobId(), slice);
            frag.setFunctionData(job.getFunctionData());
            frag.setCodeArchive(job.getCodeArchive());
            parts.add(frag);
        }

        return parts;
    }

    private void schedulingLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            ComputeJob job = null;
            try {
                job = jobQueue.take();
                System.out.println("[Coordinator] Received job " + job.getJobId());

                List<JobFragment> parts = split(job);
                ResultCollector collector = new ResultCollector(job.getJobId(), parts);
                collectors.put(job.getJobId(), collector);

                List<NodeInfo> nodeList = new ArrayList<>(nodes.values());
                if (nodeList.isEmpty()) {
                    outcomes.put(job.getJobId(),
                            JobOutcome.failure(job.getJobId(), "", "No compute nodes available"));
                    continue;
                }

                for (JobFragment frag : parts) {
                    boolean dispatched = false;
                    int tries = 0;

                    while (tries < nodeList.size()) {
                        NodeInfo target = nodeList.get(roundRobinIdx % nodeList.size());
                        roundRobinIdx = (roundRobinIdx + 1) % nodeList.size();

                        try {
                            dispatcher.dispatch(target.address(), target.port(), frag);
                            dispatched = true;
                            break;
                        } catch (Exception e) {
                            System.err.println("[Coordinator] Failed to reach node " + target.nodeId() + ": " + e.getMessage());
                        }
                        tries++;
                    }

                    if (!dispatched) {
                        outcomes.put(job.getJobId(),
                                JobOutcome.failure(job.getJobId(), "", "All compute nodes unreachable"));
                        break;
                    }
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                if (job != null) {
                    outcomes.put(job.getJobId(),
                            JobOutcome.failure(job.getJobId(), "", e.getMessage()));
                } else {
                    e.printStackTrace();
                }
            }
        }
    }

    public void shutdown() {
        scheduler.shutdownNow();
        httpApi.halt();
    }

    public static void main(String[] args) {
        System.out.println("Starting coordinator on port 9001...");
        new Coordinator(9001);
    }
}
