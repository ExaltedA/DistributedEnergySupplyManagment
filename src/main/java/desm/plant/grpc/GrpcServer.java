package desm.plant.grpc;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import desm.plant.core.ElectionManager;

import java.io.IOException;

public class GrpcServer {
    private final int port;
    private final ElectionManager electionManager;
    private Server server;

    public GrpcServer(int port, ElectionManager electionManager) {
        this.port = port;
        this.electionManager = electionManager;
    }

    public void start() throws IOException {
        server = ServerBuilder.forPort(port)
                .addService(new PlantServiceImpl(electionManager))
                .build()
                .start();
        System.out.println("gRPC server started on port " + port);
    }

    public void blockUntilShutdown() throws InterruptedException {
        if (server != null) {
            server.awaitTermination();
        }
    }
}


