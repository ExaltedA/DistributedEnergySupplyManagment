package desm.plant.core;

import desm.common.Peer;
import desm.plant.ElectionToken;
import desm.plant.HelloRequest;
import desm.plant.PlantServiceGrpc;
import desm.plant.Winner;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// ElectionManager is responsible for managing the election process
// it receives election tokens from other plants and decides the winner
// it also receives winner announcements from other plants and updates the state
// it also forwards election tokens to the successor plant
// it also broadcasts winner announcements to all plants
public class ElectionManager {
    // PlantState is the state of the plant, injected by constructor injection
    private final PlantState state;
    // ExecutorService is used to execute the tasks asynchronously, it will create threads on demand
    private final ExecutorService pool = Executors.newCachedThreadPool();

    public ElectionManager(PlantState state) {
        this.state = state;
    }

    public PlantState getState() { return state; }

    // onHello is called when a hello request is received from another plant
    // it updates the state with the new peers
    public void onHello(HelloRequest hello) {
        System.out.println("[PLANT] onHello from=" + hello.getMe().getId() + ", totalPeers=" + hello.getAllCount());
        List<Peer> all = new ArrayList<>();
        for (desm.plant.Peer p : hello.getAllList()) {
            all.add(new Peer(p.getId(), p.getHost(), p.getPort()));
        }
        state.setPeers(all);
    }

    // onElectionToken is called when an election token is received from another plant
    // it compares the best price and tie-break by higher ID
    // if the token is returned to the originator, it broadcasts the winner
    // otherwise, it forwards the token to the successor plant
    public void onElectionToken(ElectionToken token) {
        System.out.println("[PLANT] onElectionToken reqId=" + token.getReqId() + ", bestId=" + token.getBestPlantId() + ", bestPrice=" + token.getBestPrice());
        String reqId = token.getReqId();
        Peer succ = state.getSuccessor();
        if (succ == null) return; // only me

        // Compare best price and tie-break by higher ID
        Double myPrice = state.myPriceByReq.get(reqId);
        String bestId = token.getBestPlantId();
        double bestPrice = token.getBestPrice();
        if (myPrice != null) {
            // if my price is lower than the best price, 
            // or (tie-break) if the price is the same and my ID is higher than the best ID
            // then I become the best plant and my price becomes the best price
            if (myPrice < bestPrice || (myPrice == bestPrice && state.getMe().getId().compareTo(bestId) > 0)) {
                bestId = state.getMe().getId();
                bestPrice = myPrice;
            }
        }

        // If token returned to originator (i.e., I started this reqId and I received token again)
        // then I broadcast the winner and remove the request ID from the originByReq map
        if (state.originByReq.getOrDefault(reqId, false)) {
            System.out.println("[PLANT] Token returned to originator for reqId=" + reqId + ", winner=" + bestId + ", price=" + bestPrice);
            broadcastWinner(reqId, bestId, bestPrice);
            state.originByReq.remove(reqId);
            return;
        }
        // otherwise, I forward the token to the successor plant
        forwardToken(reqId, bestId, bestPrice, succ);
    }

    // onAnnounceWinner is called when a winner announcement is received from another plant
    // it updates the state with the winner and the price
    // if the winner is me, it sets the busy flag to true and sleeps for the amount of kwh
    // then it sets the busy flag to false
    public void onAnnounceWinner(Winner winner) {
        System.out.println("[PLANT] onAnnounceWinner reqId=" + winner.getReqId() + ", plantId=" + winner.getPlantId() + ", price=" + winner.getPrice());
        if (winner.getPlantId().equals(state.getMe().getId())) {
            // idempotency: if already completed this req, ignore duplicate announce
            if (Boolean.TRUE.equals(state.completedByReq.putIfAbsent(winner.getReqId(), true))) {
                System.out.println("[PLANT] Already completed reqId=" + winner.getReqId() + ", ignoring duplicate announce");
                return;
            }
            Integer kwh = state.kwhByReq.getOrDefault(winner.getReqId(), 0);
            state.setBusy(true);
            System.out.println("[PLANT] I'm the winner. Producing " + kwh + " kWh...");
            // sleep for the amount of kwh
            // max is 1 second to avoid division by zero
            try { Thread.sleep(Math.max(1, kwh)); } catch (InterruptedException ignored) {}
            state.setBusy(false);
            System.out.println("[PLANT] Production complete for reqId=" + winner.getReqId());
        }
    }

    // startElection is called when a new energy request is received
    // it stores the request ID, price, and kwh in the state
    // then it forwards the token to the successor plant
    public void startElection(String reqId, double myPrice, int kwh) {
        System.out.println("[PLANT] startElection reqId=" + reqId + ", myPrice=" + myPrice + ", kwh=" + kwh);
        state.myPriceByReq.put(reqId, myPrice);
        state.kwhByReq.put(reqId, kwh);
        state.originByReq.put(reqId, true);
        Peer succ = state.getSuccessor();
        if (succ == null) return;
        forwardToken(reqId, state.getMe().getId(), myPrice, succ);
    }

    // forwardToken is called to forward the token to the successor plant
    private void forwardToken(String reqId, String bestId, double bestPrice, Peer to) {
        System.out.println("[PLANT] forwardToken -> " + to.getId() + " reqId=" + reqId + ", bestId=" + bestId + ", bestPrice=" + bestPrice);
        // create a new channel to the successor plant
        ManagedChannel ch = ManagedChannelBuilder.forAddress(to.getHost(), to.getPort()).usePlaintext().build();
        // create a new blocking stub to the successor plant
        PlantServiceGrpc.PlantServiceBlockingStub stub = PlantServiceGrpc.newBlockingStub(ch)
                .withDeadlineAfter(1, TimeUnit.SECONDS);
        try {
            // send the election token to the successor plant
            stub.election(ElectionToken.newBuilder().setReqId(reqId).setBestPlantId(bestId).setBestPrice(bestPrice).build());
        } catch (StatusRuntimeException ignored) {
            System.out.println("[PLANT] forwardToken timeout/err to=" + to.getId());
        } finally { ch.shutdownNow(); }
    }

    private void broadcastWinner(String reqId, String plantId, double price) {
        System.out.println("[PLANT] broadcastWinner reqId=" + reqId + ", plantId=" + plantId + ", price=" + price);
        // get all plants including me
        List<Peer> all = state.getAllPeersIncludingMe();
        // create a new list of tasks to broadcast the winner to all plants
        // we use CompletableFuture to run the tasks asynchronously
        List<CompletableFuture<Void>> tasks = new ArrayList<>();
        for (Peer p : all) {
            tasks.add(CompletableFuture.runAsync(() -> {
                // create a new channel to the plant
                ManagedChannel ch = ManagedChannelBuilder.forAddress(p.getHost(), p.getPort()).usePlaintext().build();
                // create a new blocking stub to the plant
                PlantServiceGrpc.PlantServiceBlockingStub stub = PlantServiceGrpc.newBlockingStub(ch)
                        .withDeadlineAfter(1, TimeUnit.SECONDS);
                try {
                    // send the winner announcement to the plant
                    stub.announceWinner(Winner.newBuilder().setReqId(reqId).setPlantId(plantId).setPrice(price).setTimestamp(Instant.now().getEpochSecond()).build());
                } catch (Exception ignored) {
                } finally { ch.shutdownNow(); }
            }, pool));
        }
        // wait for all tasks to complete
        tasks.forEach(CompletableFuture::join);
    }
}


