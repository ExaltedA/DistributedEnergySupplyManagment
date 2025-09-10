package desm.common;

// LLM generated class for the EnergyRequest object
public class EnergyRequest {
    private String reqId;
    private long timestamp;
    private int kwh;

    public EnergyRequest() {
    }

    public EnergyRequest(String reqId, long timestamp, int kwh) {
        this.reqId = reqId;
        this.timestamp = timestamp;
        this.kwh = kwh;
    }

    public String getReqId() {
        return reqId;
    }

    public void setReqId(String reqId) {
        this.reqId = reqId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public int getKwh() {
        return kwh;
    }

    public void setKwh(int kwh) {
        this.kwh = kwh;
    }
}


