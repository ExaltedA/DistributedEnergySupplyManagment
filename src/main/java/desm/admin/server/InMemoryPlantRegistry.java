package desm.admin.server;

import desm.common.ActivePlants;
import desm.common.Peer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// InMemoryPlantRegistry is a component that manages the active plants
@Component
public class InMemoryPlantRegistry {
    // We store the active plants in a LinkedHashMap with the plant ID as the key
    // linkedhashmap maintains the order of insertion
    private final Map<String, Peer> active = new LinkedHashMap<>();

    // Register a plant, return false if the plant is already registered
    public synchronized boolean register(Peer peer) {
        if (active.containsKey(peer.getId())) {
            return false;
        }
        active.put(peer.getId(), peer);
        System.out.println("[ADMIN] Registry size now " + active.size());
        return true;
    }

    // Return a snapshot(list) of the active plants
    public synchronized ActivePlants snapshot() {
        return new ActivePlants(new ArrayList<>(active.values()));
    }

    // Return a list of the active plants, synchronized to ensure thread safety
    // synchronized to ensure thread safety, because we read from the map which can be modified by other threads
    public synchronized List<Peer> list() {
        return new ArrayList<>(active.values());
    }

    // Unregister a plant by id, return true if it existed
    public synchronized boolean unregister(String plantId) {
        boolean removed = active.remove(plantId) != null;
        if (removed) System.out.println("[ADMIN] Unregistered: " + plantId + "; total=" + active.size());
        return removed;
    }
}


