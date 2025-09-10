package desm.plant.core;

import desm.common.Peer;
import desm.plant.HelloRequest;
import desm.plant.PlantServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// HelloSender is responsible for sending hello requests to all plants
// it also recomputes the successor after sending the hello requests
public class HelloSender {
    // PlantState is the state of the plant, injected by constructor injection
    private final PlantState state;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    public HelloSender(PlantState state) {
        this.state = state;
    }

    // broadcastHello is called to send hello requests to all plants
    // it recomputes the successor after sending the hello requests
    public void broadcastHello() {
        // get all plants including me
        List<Peer> all = state.getAllPeersIncludingMe();
        System.out.println("[PLANT] Broadcasting hello to " + (all.size()-1) + " peers");
        
        // create a new hello request
        desm.plant.Peer me = desm.plant.Peer.newBuilder().setId(state.getMe().getId()).setHost(state.getMe().getHost()).setPort(state.getMe().getPort()).build();
        HelloRequest hello = HelloRequest.newBuilder().setMe(me).addAllAll(convert(all)).build();
       
        // create a new list of tasks to send hello requests to all plants
        // we use CompletableFuture to run the tasks asynchronously
        for (Peer p : all) {
            if (p.getId().equals(state.getMe().getId())) continue;
            // join the task to wait for it to complete
            CompletableFuture.runAsync(() -> sendHello(p, hello), pool).join();
        }
        // recompute the successor after sending the hello requests
        state.recomputeSuccessor();
    }

    // broadcastExit is called to notify peers that this plant is leaving
    public void broadcastExit() {
        List<Peer> all = state.getAllPeersIncludingMe();
        desm.plant.Peer me = desm.plant.Peer.newBuilder().setId(state.getMe().getId()).setHost(state.getMe().getHost()).setPort(state.getMe().getPort()).build();
        for (Peer p : all) {
            if (p.getId().equals(state.getMe().getId())) continue;
            ManagedChannel ch = ManagedChannelBuilder.forAddress(p.getHost(), p.getPort()).usePlaintext().build();
            try {
                PlantServiceGrpc.newBlockingStub(ch).withDeadlineAfter(1, TimeUnit.SECONDS).exit(me);
                System.out.println("[PLANT] -> exit notice sent to " + p.getId());
            } catch (Exception ignored) {
                System.out.println("[PLANT] exit notice failed to " + p.getId());
            } finally { ch.shutdownNow(); }
        }
    }

    // convert is a convenience method to convert the list of peers to a list of desm.plant.Peer
    // it is used to send hello requests to all plants
    private java.util.List<desm.plant.Peer> convert(List<Peer> peers) {
        java.util.ArrayList<desm.plant.Peer> out = new java.util.ArrayList<>();
        for (Peer p : peers) out.add(desm.plant.Peer.newBuilder().setId(p.getId()).setHost(p.getHost()).setPort(p.getPort()).build());
        return out;
    }

    // sendHello is called to send hello requests to a specific plant
    // it creates a new channel to the plant and sends the hello request
    // it then shuts down the channel
    private void sendHello(Peer target, HelloRequest hello) {
        System.out.println("[PLANT] -> hello to " + target.getId());
        ManagedChannel ch = ManagedChannelBuilder.forAddress(target.getHost(), target.getPort()).usePlaintext().build();
        try {
            // send the hello request to the plant using the blocking stub
            PlantServiceGrpc.newBlockingStub(ch).withDeadlineAfter(1, TimeUnit.SECONDS).hello(hello);
        } catch (Exception ignored) {
            System.out.println("[PLANT] hello failed to " + target.getId());
        } finally { ch.shutdownNow(); }
    }
}


