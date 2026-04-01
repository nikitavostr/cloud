package computing.coordinator;

public class NodeInfo {

    private final String nodeId;
    private final String address;
    private final int port;
    private volatile long lastSeen;

    public NodeInfo(String nodeId, String address, int port) {
        this.nodeId = nodeId;
        this.address = address;
        this.port = port;
        this.lastSeen = System.currentTimeMillis();
    }

    public void touch() {
        this.lastSeen = System.currentTimeMillis();
    }

    public String nodeId()   { return nodeId; }
    public String address()  { return address; }
    public int port()        { return port; }
    public long lastSeen()   { return lastSeen; }
}
