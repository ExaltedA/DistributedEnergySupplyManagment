## DESM (Distributed Energy Supply Management)

Single-module Gradle project containing four runnable processes:
- Admin Server (Spring Boot REST + MQTT subscriber)
- Provider (MQTT publisher)
- Thermal Power Plant (gRPC server/client + MQTT)
- Admin Client (CLI via REST)

### Prerequisites
- Java 11 available locally (required for Gradle 6.x tooling used by this project)
- Mosquitto MQTT broker on tcp://localhost:1883

macOS helpers:
```bash
brew install mosquitto
brew services start mosquitto

# Use Java 11 for Gradle tasks
export JAVA_HOME=$(/usr/libexec/java_home -v 11)
export PATH="$JAVA_HOME/bin:$PATH"
java -version
```

### Build
```bash
# Generate gRPC sources and build
./gradlew generateProto
./gradlew clean build
```

### Run commands
Keep JAVA_HOME set to 11 while running via Gradle.
```
export JAVA_HOME=$(/usr/libexec/java_home -v 11)
export PATH="$JAVA_HOME/bin:$PATH"
```
Admin Server (8080):
```bash
./gradlew runAdminServer
```

Start several Plants (distinct ids/ports):
```bash
./gradlew runPlant --args="--id P1 --host localhost --port 50051 --admin http://localhost:8080"
./gradlew runPlant --args="--id P2 --host localhost --port 50052 --admin http://localhost:8080"
./gradlew runPlant --args="--id P3 --host localhost --port 50053 --admin http://localhost:8080"
./gradlew runPlant --args="--id P4 --host localhost --port 50054 --admin http://localhost:8080"
```

Provider (publishes energy requests every 10s):
```bash
./gradlew runProvider
```

Admin Client (CLI):
```bash
./gradlew runAdminClient
```

Simulate a plant leaving the network (manual for demo):
```bash
# Stop a running plant process from the terminal that started it (Ctrl+C)
# or kill the recorded PID if you saved it:
kill <plant_pid>

# Then re-run another plant to show ring reforming
./gradlew runPlant --args="--id P5 --host localhost --port 50055 --admin http://localhost:8080"
```

### Project layout
```
src/main/java/desm/
  admin/server/...        # Spring Boot REST + MQTT subscriber
  admin/client/...        # CLI
  provider/...            # MQTT publisher
  plant/...               # gRPC server/client + MQTT
  common/...              # DTOs, utils, concurrency
src/main/proto/plant.proto
```

### gRPC codegen
Place `src/main/proto/plant.proto`. Stubs are generated into `build/generated/source/proto/main/{java,grpc}` during `generateProto`/`build`.

### MQTT topics
- desm/energy/requests (QoS 1)
- desm/pollution/reports (QoS 1)

### REST API (Admin Server)
- POST /plants/register → register a plant and return active peers
- GET  /plants → list active plants
- GET  /pollution/avg?from=..&to=..[&plantId=..] → average CO₂

### Quick checks
MQTT:
```bash
mosquitto_sub -t desm/energy/requests -v
mosquitto_sub -t desm/pollution/reports -v
```

REST:
```bash
curl -s localhost:8080/plants | jq
curl -s "localhost:8080/pollution/avg?from=$(date -v-1M +%s)&to=$(date +%s)" | jq
```

### Notes
- Keep JAVA_HOME pointing to a Java 11 runtime when using Gradle tasks with this project version. You may run packaged apps on newer JDKs separately if needed.

<img src='./assets/img_1.png'>

<img src='./assets/meme.jpg' width="350" height="500">