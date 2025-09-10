package desm.admin.server;

import desm.common.ActivePlants;
import desm.common.AvgResponse;
import desm.common.Peer;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// AdminController is a REST controller that handles the requests from the admin client
@RestController
public class AdminController {
    // InMemoryPlantRegistry and InMemoryPollutionStore are injected by constructor injection
    private final InMemoryPlantRegistry registry;
    private final InMemoryPollutionStore pollutionStore;

    public AdminController(InMemoryPlantRegistry registry, InMemoryPollutionStore pollutionStore) {
        this.registry = registry;
        this.pollutionStore = pollutionStore;
    }

    // Register a plant endpoint
    @PostMapping("/plants/register")
    public ResponseEntity<ActivePlants> register(@RequestBody Peer me) {
        System.out.println("[ADMIN] Register request: " + me.getId() + " @ " + me.getHost() + ":" + me.getPort());
        boolean ok = registry.register(me);
        // If the plant is already registered, return a 409 conflict
        if (!ok) {
            System.out.println("[ADMIN] Reject duplicate plant id: " + me.getId());
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        // If the plant is registered successfully, return a 201 created and the list of active plants
        System.out.println("[ADMIN] Registered: " + me.getId() + "; total=" + registry.list().size());
        return ResponseEntity.status(HttpStatus.CREATED).body(registry.snapshot());
    }

    // Unregister a plant endpoint
    @PostMapping("/plants/unregister")
    public ResponseEntity<Void> unregister(@RequestParam("id") String plantId) {
        System.out.println("[ADMIN] Unregister request: id=" + plantId);
        boolean removed = registry.unregister(plantId);
        return removed ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    // List plants endpoint
    @GetMapping("/plants")
    public ActivePlants list() {
        System.out.println("[ADMIN] List plants");
        return registry.snapshot();
    }

    // Average CO2 endpoint
    @GetMapping("/pollution/avg")
    public AvgResponse avg(@RequestParam long from, @RequestParam long to,
                           @RequestParam(required = false) String plantId) {
        System.out.println("[ADMIN] Avg query: from=" + from + ", to=" + to + (plantId != null ? ", plantId=" + plantId : ""));
        double v = pollutionStore.average(from, to, plantId);
        System.out.println("[ADMIN] Avg result: " + v);
        return new AvgResponse(v);
    }
}


