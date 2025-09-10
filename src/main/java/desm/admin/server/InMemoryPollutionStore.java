package desm.admin.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

// PollutionEntry is a class that represents a pollution measurements
class PollutionEntry {
    final long timestamp;
    final String plantId;
    final double value;

    PollutionEntry(long timestamp, String plantId, double value) {
        this.timestamp = timestamp;
        this.plantId = plantId;
        this.value = value;
    }
}

// InMemoryPollutionStore is a component that manages the pollution measurements
@Component
public class InMemoryPollutionStore {
    // We store the pollution measurements in a HashMap with the plant ID as the key
    // HashMap is used because it provides O(1) time complexity for both insertion and lookup
    // order is not important here, as we have timestamps for each measurement
    private final Map<String, List<PollutionEntry>> byPlant = new HashMap<>();

    // Append a pollution measurement to the store, create a new list if the plant ID is not found
    // synchronized to ensure thread safety, because we are modifying the map
    public synchronized void append(String plantId, long timestamp, double value) {
        byPlant.computeIfAbsent(plantId, k -> new ArrayList<>()).add(new PollutionEntry(timestamp, plantId, value));
    }
    // Calculate the average pollution value for a given plant ID, timestamp range
    // synchronized to ensure thread safety, because we are reading from the map
    public synchronized double average(long from, long to, String plantId) {
        double sum = 0.0;
        int count = 0;
        // If a plant ID is provided, calculate the average for that plant
        // If not found, empty list is returned which won't start the loop
        if (plantId != null) {
            List<PollutionEntry> list = byPlant.getOrDefault(plantId, new ArrayList<>());
            for (PollutionEntry e : list) {
                if (e.timestamp >= from && e.timestamp <= to) {
                    sum += e.value;
                    count++;
                }
            }
            // If no plant ID is provided, calculate the average for all plants in the given timestamp range
        } else {
            for (List<PollutionEntry> list : byPlant.values()) {
                for (PollutionEntry e : list) {
                    if (e.timestamp >= from && e.timestamp <= to) {
                        sum += e.value;
                        count++;
                    }
                }
            }
        }
        // If no measurements are found, return 0.0
        return count == 0 ? 0.0 : (sum / count);
    }
}


