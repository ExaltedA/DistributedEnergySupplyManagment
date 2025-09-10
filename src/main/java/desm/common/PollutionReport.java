package desm.common;

import java.util.List;

// LLM generated class for the PollutionReport object
public class PollutionReport {
    private String plantId;
    private long timestamp;
    private List<Double> averages;

    public PollutionReport() {
    }

    public PollutionReport(String plantId, long timestamp, List<Double> averages) {
        this.plantId = plantId;
        this.timestamp = timestamp;
        this.averages = averages;
    }

    public String getPlantId() {
        return plantId;
    }

    public void setPlantId(String plantId) {
        this.plantId = plantId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public List<Double> getAverages() {
        return averages;
    }

    public void setAverages(List<Double> averages) {
        this.averages = averages;
    }
}


