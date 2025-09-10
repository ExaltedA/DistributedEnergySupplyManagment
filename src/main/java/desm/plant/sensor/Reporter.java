package desm.plant.sensor;

import com.google.gson.Gson;
import desm.common.PollutionReport;
import desm.common.Topics;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MqttDefaultFilePersistence;

import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import Simulators.Buffer;
import Simulators.Measurement;

// Reporter is responsible for reporting the pollution measurements to the MQTT broker
// it reads the measurements from the buffer and calculates the average pollution level
// it then publishes the pollution report to the MQTT broker
public class Reporter implements Runnable {
    private final String plantId;
    private final Buffer buffer;
    private final List<Double> rolling = new ArrayList<>();

    public Reporter(String plantId, Buffer buffer) {
        this.plantId = plantId;
        this.buffer = buffer;
    }

    @Override
    public void run() {
        try {
            // create a new MQTT client and connect to the broker
            String tmp = System.getProperty("java.io.tmpdir") + "/desm-mqtt";
            MqttClient client = new MqttClient("tcp://localhost:1883", "plant-reporter-" + UUID.randomUUID(), new MqttDefaultFilePersistence(tmp));
            MqttConnectOptions opts = new MqttConnectOptions();
            opts.setAutomaticReconnect(true);
            opts.setCleanSession(true);
            client.connect(opts);
            System.out.println("[PLANT/Reporter] Connected to MQTT. Reporting to " + Topics.POLLUTION_REPORTS);

            // add a shutdown hook to disconnect and close the MQTT client when the program exits
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { if (client.isConnected()) client.disconnect(); } catch (Exception ignored) {}
                try { client.close(); } catch (Exception ignored) {}
            }));
            Gson gson = new Gson();

            // while the program is running, read the measurements from the buffer and calculate the average pollution level
            // then publish the pollution report to the MQTT broker
            while (true) {
                Thread.sleep(10_000);
                List<Measurement> ms = buffer.readAllAndClean();
                System.out.println("[PLANT/Reporter] Read measurements=" + ms.size());
                // add the measurements to the rolling buffer
                for (Measurement m : ms) {
                    rolling.add(m.getValue());
                }
                // Sliding window over rolling buffer: window 8, step 4
                List<Double> avgs = new ArrayList<>();
                // while the rolling buffer has at least 8 measurements, calculate the average
                while (rolling.size() >= 8) {
                    double s = 0; for (int j = 0; j < 8; j++) s += rolling.get(j);
                    avgs.add(s / 8.0);
                    // keep overlap: remove first 4
                    rolling.subList(0, 4).clear();
                }
                // if there are no averages, continue
                if (avgs.isEmpty()) { System.out.println("[PLANT/Reporter] No full windows yet"); continue; }
                // get the current time in seconds
                long ts = LocalTime.now().toSecondOfDay();
                // create a new pollution report
                PollutionReport report = new PollutionReport(plantId, ts, avgs);
                byte[] payload = gson.toJson(report).getBytes(StandardCharsets.UTF_8);
                MqttMessage msg = new MqttMessage(payload);
                msg.setQos(1);
                msg.setRetained(false);
                client.publish(Topics.POLLUTION_REPORTS, msg);
                System.out.println("[PLANT/Reporter] Published " + avgs.size() + " window avgs (ts=" + ts + ")");
            }
        } catch (Exception ignored) {}
    }
}


