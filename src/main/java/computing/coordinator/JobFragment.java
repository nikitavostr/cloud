package computing.coordinator;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Фрагмент задачи для выполнения на узле.
 * Данные хранятся как Base64-сериализованные объекты.
 */
public class JobFragment implements Serializable {

    private String parentJobId;
    private String fragmentId;
    private String functionData;
    private String codeArchive;
    private List<String> encodedChunk;

    public JobFragment() {}

    public JobFragment(String parentJobId, List<String> encodedChunk) {
        this.parentJobId = parentJobId;
        this.fragmentId = UUID.randomUUID().toString().substring(0, 8);
        this.encodedChunk = new ArrayList<>(encodedChunk);
    }

    public String getParentJobId()           { return parentJobId; }
    public void setParentJobId(String v)     { this.parentJobId = v; }

    public String getFragmentId()            { return fragmentId; }
    public void setFragmentId(String v)      { this.fragmentId = v; }

    public String getFunctionData()          { return functionData; }
    public void setFunctionData(String v)    { this.functionData = v; }

    public String getCodeArchive()           { return codeArchive; }
    public void setCodeArchive(String v)     { this.codeArchive = v; }

    public List<String> getEncodedChunk()          { return encodedChunk; }
    public void setEncodedChunk(List<String> v)    { this.encodedChunk = v; }
}
