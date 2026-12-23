# Router Resource Control

Java program for controlling router resource with OID using SNMP and JFreeChart library.

## Overview

This project monitors and controls router resources (CPU utilization and memory pools) via SNMP protocol. It features a Swing-based GUI with real-time charts displaying CPU utilization over time.

## Project Structure

```
Router-Resource-control/
├── .gitignore              # Ignores bin/, .class, IDE files
├── pom.xml                 # Maven build configuration
├── repo/                   # In-project Maven repo with ireasoning-snmp (not on Maven Central)
├── src/main/
│   ├── java/router/monitor/
│   │   ├── RouterMonitor.java      # Main UI + monitoring thread
│   │   ├── SnmpClient.java         # SNMP operations + mock mode
│   │   └── SnmpConfig.java         # OID constants
│   └── resources/
│       └── config.properties       # Configuration (snmp.mock=true by default), bundled in the jar
└── README.md
```

## Features

### ✅ Core Functionality
- **SNMP Monitoring**: Get CPU utilization (5sec, 1min, 5min) and memory pool data
- **Real-time Charts**: JFreeChart line charts showing CPU trends over time
- **Memory Monitoring**: Display used/free memory for two pool configurations
- **Start/Stop Control**: Buttons to start/stop the monitoring thread

### ✅ Mock/Simulation Mode (NEW)
- **`snmp.mock=true`** in `config.properties` enables simulation mode
- No real SNMP router required - perfect for local testing
- CPU values: Gradual fluctuations between 15% and 85% with occasional spikes
- Memory: Percentage strings between 10% and 90%
- Deterministic seed (`new Random(42)`) for reproducible testing
- Window title displays `[MOCK MODE]` when active
- All public method signatures unchanged - works seamlessly in both modes

### ✅ Thread Safety
- All UI updates dispatched via `SwingUtilities.invokeLater()`
- Proper handling of `InterruptedException` for graceful shutdown
- Consecutive IO error tracking (stops after 3 failures)

### ✅ Configuration
- **`config.properties`**: All settings externalized
  - `snmp.mock=true` - enable mock mode (default)
  - `snmp.community` - SNMP community string
  - `snmp.port` - SNMP port (default 161)
  - `snmp.version` - SNMP version (default 2c)
  - All 8 OIDs for CPU and memory monitoring
  - `refresh.interval.default` - default refresh interval in seconds
  - `target.ip.default` - default target IP

### ✅ Build System
- **Maven** build with `pom.xml`
- JFreeChart/JCommon are downloaded from Maven Central; ireasoning-snmp comes from `repo/`
- Maven Shade Plugin creates a runnable JAR with all libraries included
- `snmp.mock` property controls mock mode

## Prerequisites

- Java 21
- Maven 3.x

All libraries are resolved by Maven — nothing has to be downloaded manually:
- `org.jfree:jfreechart:1.0.19` and `org.jfree:jcommon:1.0.23` - from Maven Central
- `com.ireasoning:ireasoning-snmp:1.0` - from the in-project `repo/` folder

In Eclipse/IntelliJ, import the project as a **Maven project**.

## Running the Application

### Via Maven
```bash
cd /home/dobri/projekti/Router-Resource-control
mvn clean package -DskipTests
java -jar target/router-resource-control-1.0-SNAPSHOT.jar
```

### With Mock Mode (No Router Required)
```bash
# Just run - snmp.mock=true is the default in config.properties
java -jar target/router-resource-control-1.0-SNAPSHOT.jar
# Window will show: "Router Resource Monitor [MOCK MODE]"
# CPU values will fluctuate realistically between 15% and 85%
```

## Configuration

Defaults live in `src/main/resources/config.properties` and are bundled into the jar.
To override settings without rebuilding, put a `config.properties` in the directory you run the jar from
(e.g. containing just `snmp.mock=false`) — its values take precedence.

```properties
# SNMP Connection Settings
snmp.community=si2019
snmp.port=161
snmp.version=2c

# OIDs for monitoring
snmp.oid.cpu5sec=.1.3.6.1.4.1.9.9.109.1.1.1.1.3.1
snmp.oid.cpu1min=.1.3.6.1.4.1.9.9.109.1.1.1.1.4.1
snmp.oid.cpu5min=.1.3.6.1.4.1.9.9.109.1.1.1.1.5.1
snmp.oid.memoryname=.1.3.6.1.4.1.9.9.48.1.1.1.2.1
snmp.oid.memoryused=.1.3.6.1.4.1.9.9.48.1.1.1.5.1
snmp.oid.memoryfree=.1.3.6.1.4.1.9.9.48.1.1.1.6.1
snmp.oid.memoryname2=.1.3.6.1.4.1.9.9.48.1.1.1.2.2
snmp.oid.memoryused2=.1.3.6.1.4.1.9.9.48.1.1.1.5.2
snmp.oid.memoryfree2=.1.3.6.1.4.1.9.9.48.1.1.1.6.2

# Application settings
refresh.interval.default=5
target.ip.default=
# Set to false for real SNMP mode (no inline comments in .properties - they become part of the value)
snmp.mock=true
```

## Git History

The project has 8 commits documenting all refactoring changes:
```
626ec19 Add Maven build configuration with mock mode property
bc2540a Add mock/simulation mode for SNMP client testing
fadd3d7 Refactor: add SwingUtilities for thread safety, update classpath, improve error handling and logging
698fade Refactor: rename class, extract SNMP logic, add config, new package structure
2ebecdb Add .gitignore and remove compiled class files from tracking
7cb3914 Update README.md
dfb19d0 Update README.md
6468d00 final commit
f02ee1d Initial commit
```

## Development

### Adding New Features
1. Edit the relevant Java source file in `src/main/java/router/monitor/`
2. Update `config.properties` if adding new settings
3. Run `mvn compile` to verify compilation
4. Run `mvn clean package -DskipTests` to build the JAR

### Mock Mode Testing
- With `snmp.mock=true`, the application works without any SNMP router
- CPU values gradually fluctuate between 15-85% with occasional random spikes
- Memory values show realistic percentage strings
- Useful for development and testing without network equipment

## License

This project is open source. See the original commit history for more details.