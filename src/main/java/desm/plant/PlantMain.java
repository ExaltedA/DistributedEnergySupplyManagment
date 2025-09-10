package desm.plant;

import com.google.gson.Gson;
import desm.common.ActivePlants;
import desm.common.Peer;
import desm.common.Topics;
import desm.plant.core.ElectionManager;
import desm.plant.core.PlantState;
import Simulators.Buffer;
import Simulators.PollutionSensor;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

// PlantMain is the main class for the plant
public class PlantMain {
    public static void main(String[] args) throws Exception {
        // parse the arguments or use defaults
        Map<String, String> cfg = Args.parse(args);
        String id = required(cfg, "--id");
        String host = cfg.getOrDefault("--host", "localhost");
        int port = Integer.parseInt(cfg.getOrDefault("--port", "50051"));
        String admin = required(cfg, "--admin");

        // create a new peer
        Peer me = new Peer(id, host, port);
        // register the plant by calling the admin server
        ActivePlants peers = register(admin, me);
        // print the active plants
        System.out.println("[PLANT] Registered as " + id + " on gRPC=" + host + ":" + port + ", peers=" + peers.getActive().size());

        // create a new plant state
        PlantState state = new PlantState(me, peers.getActive());
        // create a new election manager
        ElectionManager electionManager = new ElectionManager(state);

        // start the MQTT consumer
        startMqttConsumer(electionManager, state);

        // Sensor + buffer + reporter using provided simulator interfaces
        Buffer buffer = new desm.plant.sensor.SlidingWindowBufferImpl();
        Thread sensor = new PollutionSensor(buffer);
        sensor.setDaemon(true);
        sensor.start();
        Thread reporter = new Thread(new desm.plant.sensor.Reporter(id, buffer), "reporter");
        reporter.setDaemon(true);
        reporter.start();

        // Send hello to peers to form ring
        System.out.println("[PLANT] Forming ring (hello)...");
        desm.plant.core.HelloSender helloSender = new desm.plant.core.HelloSender(state);
        helloSender.broadcastHello();

        desm.plant.grpc.GrpcServer grpc = new desm.plant.grpc.GrpcServer(port, electionManager);
        grpc.start();
        System.out.println("[PLANT] gRPC server up. Waiting for requests...");

        // listen for 'exit' from stdin on a background thread
        new Thread(() -> {
            try (java.util.Scanner sc = new java.util.Scanner(System.in)) {
                while (true) {
                    if (!sc.hasNextLine()) { try { Thread.sleep(200); } catch (InterruptedException ignored) {} continue; }
                    String line = sc.nextLine().trim();
                    if ("exit".equalsIgnoreCase(line)) {
                        System.out.println("[PLANT] Exit command received. Notifying peers and admin...");
                        try { helloSender.broadcastExit(); } catch (Exception ignored) {}
                        try {
                            java.net.http.HttpClient http = java.net.http.HttpClient.newHttpClient();
                            String url = admin + "/plants/unregister?id=" + id;
                            java.net.http.HttpRequest req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).POST(java.net.http.HttpRequest.BodyPublishers.noBody()).build();
                            http.send(req, java.net.http.HttpResponse.BodyHandlers.discarding());
                            System.out.println("[PLANT] Unregister request sent to admin");
                        } catch (Exception e) {
                            System.out.println("[PLANT] Failed to unregister from admin: " + e.getMessage());
                        }
                        System.out.println("[PLANT] Shutting down...");
                        System.exit(0);
                    }
                }
            }
        }, "exit-listener").start();
        // block until the gRPC server is shutdown
        grpc.blockUntilShutdown();
    }

    private static void startMqttConsumer(desm.plant.core.ElectionManager electionManager, desm.plant.core.PlantState state) throws MqttException {
        MqttClient client = new MqttClient("tcp://localhost:1883", "plant-" + UUID.randomUUID());
        MqttConnectOptions opts = new MqttConnectOptions();
        opts.setAutomaticReconnect(true);
        opts.setCleanSession(true);
        client.setCallback(new MqttCallbackExtended() {
            @Override public void connectComplete(boolean reconnect, String serverURI) {
                System.out.println("[PLANT] MQTT connected (reconnect=" + reconnect + ") -> " + serverURI);
                try { client.subscribe(Topics.ENERGY_REQUESTS, 1); } catch (MqttException ignored) {}
            }
            @Override public void connectionLost(Throwable cause) { }

            // handle the energy request, calculate the price, and start the election
            @Override public void messageArrived(String topic, MqttMessage message) {
                try {
                    desm.common.EnergyRequest req = new com.google.gson.Gson().fromJson(new String(message.getPayload(), StandardCharsets.UTF_8), desm.common.EnergyRequest.class);
                    System.out.println("[PLANT] Energy request received reqId=" + req.getReqId() + ", kWh=" + req.getKwh());
                    if (state.isBusy()) return; // skip bidding if busy
                    double price = 0.1 + new java.util.Random().nextDouble() * 0.8; // [0.1,0.9]
                    System.out.println("[PLANT] Bidding price=" + price);
                    electionManager.startElection(req.getReqId(), price, req.getKwh());
                } catch (Exception ignored) {}
            }
            @Override public void deliveryComplete(org.eclipse.paho.client.mqttv3.IMqttDeliveryToken token) { }
        });
        client.connect(opts);
        // add a shutdown hook to disconnect and close the MQTT client when the program exits
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { if (client.isConnected()) client.disconnect(); } catch (Exception ignored) {}
            try { client.close(); } catch (Exception ignored) {}
        }));
        System.out.println("Plant MQTT subscribed to " + Topics.ENERGY_REQUESTS);
    }

    // register is called to register the plant with the admin server
    // it creates a new HTTP client and sends a POST request to the admin server
    // it returns the active plants
    private static ActivePlants register(String adminBaseUrl, Peer me) throws Exception {
        Gson gson = new Gson();
        HttpClient http = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(adminBaseUrl + "/plants/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(me)))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() == 201) {
            return gson.fromJson(resp.body(), ActivePlants.class);
        } else if (resp.statusCode() == 409) {
            throw new IllegalStateException("Plant id already registered");
        } else {
            throw new IllegalStateException("Unexpected status: " + resp.statusCode());
        }
    }

    // required is called to get a required argument from the configuration
    // it throws an exception if the argument is not present
    private static String required(Map<String, String> cfg, String key) {
        String v = cfg.get(key);
        if (v == null || v.isEmpty()) throw new IllegalArgumentException("Missing required arg: " + key);
        return v;
    }

    // Args is a static class that parses the arguments
    // it creates a new hash map and parses the arguments
    // it returns the parsed arguments
    static class Args {
        static Map<String, String> parse(String[] args) {
            java.util.HashMap<String, String> m = new java.util.HashMap<>();
            for (int i = 0; i < args.length; i += 2) {
                String k = args[i];
                String v = (i + 1) < args.length ? args[i + 1] : "";
                m.put(k, v);
            }
            return m;
        }
    }
}
