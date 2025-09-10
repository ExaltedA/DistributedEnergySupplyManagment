package desm.plant.core;

import desm.common.Peer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

// PlantState is the state of the plant
// it contains the peers, successor, busy flag, and election tracking and request context
public class PlantState {
    private final Peer me;
    private final Map<String, Peer> peersById = new ConcurrentHashMap<>();
    private volatile Peer successor;
    // busy flag is used to indicate if the plant is busy
    private final AtomicBoolean busy = new AtomicBoolean(false);

    // Election tracking and request context
    public final Map<String, Double> myPriceByReq = new ConcurrentHashMap<>();
    public final Map<String, Integer> kwhByReq = new ConcurrentHashMap<>();
    public final Map<String, Boolean> originByReq = new ConcurrentHashMap<>();
    public final Map<String, Boolean> seenTokenReq = new ConcurrentHashMap<>();
    public final Map<String, Boolean> completedByReq = new ConcurrentHashMap<>();

    public PlantState(Peer me, List<Peer> initialPeers) {
        this.me = me;
        // initialize the peers by ID
        if (initialPeers != null) {
            for (Peer p : initialPeers) {
                if (!p.getId().equals(me.getId())) peersById.put(p.getId(), p);
            }
        }
        // recompute the successor
        recomputeSuccessor();
    }

    public Peer getMe() { return me; }

    public Peer getSuccessor() { return successor; }

    // setPeers is called to set the peers when a hello request is received from another plant
    public void setPeers(List<Peer> peers) {
        peersById.clear();
        for (Peer p : peers) {
            if (!p.getId().equals(me.getId())) peersById.put(p.getId(), p);
        }
        recomputeSuccessor();
    }

    // remove a peer from the state and recompute successor
    public void removePeer(String peerId) {
        peersById.remove(peerId);
        recomputeSuccessor();
    }

    // getAllPeersIncludingMe is called to get all peers including me
    // it returns a list of peers sorted by ID
    public List<Peer> getAllPeersIncludingMe() {
        List<Peer> list = new ArrayList<>(peersById.values());
        list.add(me);
        list.sort(Comparator.comparing(Peer::getId));
        return Collections.unmodifiableList(list);
    }

    // recomputeSuccessor is called to recompute the successor
    // it gets all peers including me, sorts them by ID, and finds the next peer
    // if the next peer is me, the successor is null
    // otherwise, the successor is the next peer
    public void recomputeSuccessor() {
        List<Peer> sorted = getAllPeersIncludingMe();
        int idx = -1;
        for (int i = 0; i < sorted.size(); i++) {
            if (sorted.get(i).getId().equals(me.getId())) { idx = i; break; }
        }
        Peer next = sorted.get((idx + 1) % sorted.size());
        successor = next.getId().equals(me.getId()) ? null : next;
    }

    public boolean isBusy() { return busy.get(); }
    public void setBusy(boolean v) { busy.set(v); }
}


