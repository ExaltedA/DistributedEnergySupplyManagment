package desm.plant.sensor;

import Simulators.Buffer;
import Simulators.Measurement;

import java.util.ArrayList;
import java.util.List;

// SlidingWindowBufferImpl is a implementation of the Buffer interface
// it stores the measurements in a list and returns the measurements in a list
// it is used to store the pollution measurements
public class SlidingWindowBufferImpl implements Buffer {
    private final List<Measurement> measurements = new ArrayList<>();

    @Override
    public synchronized void addMeasurement(Measurement m) {
        measurements.add(m);
        notifyAll();
    }

    @Override
    public synchronized List<Measurement> readAllAndClean() {
        List<Measurement> out = new ArrayList<>(measurements);
        measurements.clear();
        return out;
    }
}


