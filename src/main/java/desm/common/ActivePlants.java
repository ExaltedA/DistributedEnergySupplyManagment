package desm.common;

import java.util.ArrayList;
import java.util.List;
// LLM generated class for the ActivePlants object
public class ActivePlants {
    private List<Peer> active = new ArrayList<>();

    public ActivePlants() {
    }

    public ActivePlants(List<Peer> active) {
        this.active = active;
    }

    public List<Peer> getActive() {
        return active;
    }

    public void setActive(List<Peer> active) {
        this.active = active;
    }
}


