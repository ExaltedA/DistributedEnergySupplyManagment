package desm.provider;

import com.google.gson.Gson;
import desm.common.EnergyRequest;
import desm.common.Topics;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MqttDefaultFilePersistence;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Random;
import java.util.UUID;

// ProviderMain is the main class for the provider 
// it publishes energy requests every 10 seconds to the energy requests topic
public class ProviderMain {
    public static void main(String[] args) throws Exception {
        // create a new Gson instance, random generator, and temporary directory for the MQTT client
        Gson gson = new Gson();
        Random rnd = new Random();
        String tmp = System.getProperty("java.io.tmpdir") + "/desm-mqtt";
        
        // create a new MQTT client and connect to the broker
        MqttClient client = new MqttClient("tcp://localhost:1883", "provider-" + UUID.randomUUID(), new MqttDefaultFilePersistence(tmp));
        MqttConnectOptions opts = new MqttConnectOptions();
        opts.setAutomaticReconnect(true);
        opts.setCleanSession(true);
        client.connect(opts);
       
        // add a shutdown hook to disconnect and close the MQTT client when the program exits
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { if (client.isConnected()) client.disconnect(); } catch (Exception ignored) {}
            try { client.close(); } catch (Exception ignored) {}
        }));
        System.out.println("[PROVIDER] Started. Publishing energy requests every 10s → " + Topics.ENERGY_REQUESTS);
        
        // publish energy request for a random amount between 5000 and 15000 kWh
        // then sleep for 10 seconds, then repeat
        while (true) {
            int kwh = 5000 + rnd.nextInt(10001); // [5000,15000]
            EnergyRequest req = new EnergyRequest(UUID.randomUUID().toString(), Instant.now().getEpochSecond(), kwh);
            System.out.println("[PROVIDER] Publish reqId=" + req.getReqId() + ", kWh=" + kwh);
            byte[] payload = gson.toJson(req).getBytes(StandardCharsets.UTF_8);
            MqttMessage msg = new MqttMessage(payload);
            msg.setQos(1);
            msg.setRetained(false);
            client.publish(Topics.ENERGY_REQUESTS, msg);
            Thread.sleep(10_000);
        }
    }
}
