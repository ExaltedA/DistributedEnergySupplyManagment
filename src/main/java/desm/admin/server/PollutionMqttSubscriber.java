package desm.admin.server;

import com.google.gson.Gson;
import desm.common.PollutionReport;
import desm.common.Topics;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MqttDefaultFilePersistence;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

// PollutionMqttSubscriber is a component that subscribes to the pollution reports topic 
// and stores the pollution measurements in the InMemoryPollutionStore
@Component
public class PollutionMqttSubscriber {
    private final InMemoryPollutionStore pollutionStore;
    private final Gson gson = new Gson();
    private MqttClient client;
    // InMemoryPollutionStore is injected by constructor injection
    public PollutionMqttSubscriber(InMemoryPollutionStore pollutionStore) {
        this.pollutionStore = pollutionStore;
    }

    // After the component is constructed, start the connection with retry
    @PostConstruct
    public void start() {
        System.out.println("[ADMIN] Pollution MQTT subscriber starting...");
        connectWithRetry();
    }
    // Connect with retry, if the connection is lost, try to reconnect with exponential backoff
    private void connectWithRetry() {
        int backoffMs = 1000;
        while (true) {
            try {
                // we need to store the MQTT client in a file to ensure that the client is not lost when the server restarts
                // so when we restart the server, the client will be able to reconnect to the broker without losing any messages
                String tmp = System.getProperty("java.io.tmpdir") + "/desm-mqtt";
                client = new MqttClient("tcp://localhost:1883", "admin-" + UUID.randomUUID(), new MqttDefaultFilePersistence(tmp));
                MqttConnectOptions opts = new MqttConnectOptions();
                // automatically reconnect if the connection is lost
                opts.setAutomaticReconnect(true);
                // clean the session when the client connects
                opts.setCleanSession(true);
                // set the callback for the client to handle the messages
                client.setCallback(new MqttCallbackExtended() {
                    @Override public void connectComplete(boolean reconnect, String serverURI) {
                        System.out.println("[ADMIN] MQTT connected (reconnect=" + reconnect + ") -> " + serverURI);
                        try {
                            // subscribe to the pollution reports topic
                            client.subscribe(Topics.POLLUTION_REPORTS, 1);
                            System.out.println("[ADMIN] Subscribed to " + Topics.POLLUTION_REPORTS);
                        } catch (MqttException e) {
                            // ignore
                        }
                    }
                   
                    // if the connection is lost, do nothing because we will automatically reconnect
                    @Override public void connectionLost(Throwable cause) { }
                   
                    // if the message is arrived, parse the message and store the pollution measurements in the InMemoryPollutionStore
                    @Override public void messageArrived(String topic, MqttMessage message) {
                        String json = new String(message.getPayload(), StandardCharsets.UTF_8);
                        try {
                            PollutionReport r = gson.fromJson(json, PollutionReport.class);
                            long ts = r.getTimestamp();
                            String pid = r.getPlantId();
                            System.out.println("[ADMIN] Pollution report from=" + pid + ", ts=" + ts + ", windows=" + (r.getAverages()==null?0:r.getAverages().size()));
                            if (r.getAverages() != null) {
                                for (Double v : r.getAverages()) {
                                    pollutionStore.append(pid, ts, v);
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                    
                    @Override public void deliveryComplete(IMqttDeliveryToken token) { }
                });
                client.connect(opts);
                System.out.println("[ADMIN] Pollution MQTT subscriber started.");
                break;
            } catch (Exception e) {
                System.out.println("[ADMIN] MQTT connect failed, retrying in " + backoffMs + "ms");
                try { Thread.sleep(backoffMs); } catch (InterruptedException ignored) {}
                backoffMs = Math.min(backoffMs * 2, 30000);
            }
        }
    }

    InMemoryPollutionStore getStore() {
        return pollutionStore;
    }
}


