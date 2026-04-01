package computing.coordinator;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;

public class FragmentDispatcher {

    private final ObjectMapper json = new ObjectMapper();

    public void dispatch(String host, int port, JobFragment fragment) throws Exception {
        URI uri = URI.create("http://" + host + ":" + port + "/compute");
        HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();

        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(10000);

        byte[] payload = json.writeValueAsBytes(fragment);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }

        int code = conn.getResponseCode();
        if (code != 202) {
            String errBody = "";
            try (InputStream err = conn.getErrorStream()) {
                if (err != null) errBody = new String(err.readAllBytes());
            }
            throw new RuntimeException("Node returned " + code + ": " + errBody);
        }
    }
}
