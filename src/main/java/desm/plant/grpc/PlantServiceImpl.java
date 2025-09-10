package desm.plant.grpc;

import io.grpc.stub.StreamObserver;

// Generated classes will be available after codegen
import desm.plant.PlantServiceGrpc;
import desm.plant.Ack;
import desm.plant.HelloRequest;
import desm.plant.ElectionToken;
import desm.plant.Winner;
import desm.plant.core.ElectionManager;
import desm.plant.core.PlantState;

public class PlantServiceImpl extends PlantServiceGrpc.PlantServiceImplBase {
    private final ElectionManager electionManager;
    private final PlantState state;

    public PlantServiceImpl(ElectionManager electionManager) {
        this.electionManager = electionManager;
        this.state = electionManager.getState();
    }
    @Override
    public void hello(HelloRequest request, StreamObserver<Ack> responseObserver) {
        System.out.println("[PLANT/gRPC] Hello received from=" + request.getMe().getId() + ", peers=" + request.getAllCount());
        electionManager.onHello(request);
        responseObserver.onNext(Ack.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void election(ElectionToken request, StreamObserver<Ack> responseObserver) {
        System.out.println("[PLANT/gRPC] Election token reqId=" + request.getReqId() + ", bestId=" + request.getBestPlantId() + ", bestPrice=" + request.getBestPrice());
        electionManager.onElectionToken(request);
        responseObserver.onNext(Ack.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void announceWinner(Winner request, StreamObserver<Ack> responseObserver) {
        System.out.println("[PLANT/gRPC] Winner announced reqId=" + request.getReqId() + ", plantId=" + request.getPlantId() + ", price=" + request.getPrice());
        electionManager.onAnnounceWinner(request);
        responseObserver.onNext(Ack.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void exit(desm.plant.Peer request, StreamObserver<Ack> responseObserver) {
        System.out.println("[PLANT/gRPC] Exit received from=" + request.getId());
        state.removePeer(request.getId());
        responseObserver.onNext(Ack.newBuilder().build());
        responseObserver.onCompleted();
    }
}


