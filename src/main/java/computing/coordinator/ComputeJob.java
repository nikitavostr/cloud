package computing.coordinator;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Входящая задача от клиента. Входные данные хранятся как Base64-сериализованные объекты,
 * что позволяет передавать значения произвольного типа.
 */
public class ComputeJob implements Serializable {

    private String jobId;
    private String functionData;
    private String codeArchive;
    private List<String> encodedInputs;
    private String replyTo;

    public ComputeJob() {}

    public ComputeJob(String functionData, String codeArchive,
                      List<String> encodedInputs, String replyTo) {
        this.jobId = UUID.randomUUID().toString().substring(0, 12);
        this.functionData = functionData;
        this.codeArchive = codeArchive;
        this.encodedInputs = new ArrayList<>(encodedInputs);
        this.replyTo = replyTo;
    }

    public String getJobId()         { return jobId; }
    public void setJobId(String v)   { this.jobId = v; }

    public String getFunctionData()         { return functionData; }
    public void setFunctionData(String v)   { this.functionData = v; }

    public String getCodeArchive()          { return codeArchive; }
    public void setCodeArchive(String v)    { this.codeArchive = v; }

    public List<String> getEncodedInputs()          { return encodedInputs; }
    public void setEncodedInputs(List<String> v)    { this.encodedInputs = v; }

    public String getReplyTo()          { return replyTo; }
    public void setReplyTo(String v)    { this.replyTo = v; }
}
