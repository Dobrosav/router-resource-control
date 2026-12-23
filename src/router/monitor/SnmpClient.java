package router.monitor;

import com.ireasoning.protocol.snmp.*;
import java.io.IOException;
import java.util.Random;

/**
 * Encapsulates SNMP client operations for router monitoring.
 * Handles connection, get requests, and parsing of SNMP responses.
 * Supports mock/simulation mode for testing without a real SNMP router.
 */
public class SnmpClient implements AutoCloseable {
    private final SnmpTarget target;
    private final SnmpSession session;

    // Mock mode simulation
    private static boolean mockMode = false;
    private static final Random random = new Random(42); // deterministic seed for reproducibility

    /**
     * Returns whether mock mode is currently enabled.
     * @return true if mock mode is active, false otherwise
     */
    public static boolean isMockMode() {
        return mockMode;
    }

    // Simulated state
    private static int cpu5secValue = 50;
    private static int cpu1minValue = 45;
    private static int cpu5minValue = 40;
    private static int memoryUsedValue = 60; // percentage
    private static int memoryFreeValue = 40; // percentage
    private static int memoryUsed2Value = 55; // percentage
    private static int memoryFree2Value = 45; // percentage

    /**
     * Creates an SNMP client for the given target.
     *
     * @param ip      Router IP address
     * @param community SNMP community string
     * @param port    SNMP port (default 161)
     * @param version SNMP version (SnmpConst.SNMPV1, SNMPV2, SNMPV3)
     * @throws IOException if session creation fails
     */
    public SnmpClient(String ip, String community, int port, int version) throws IOException {
        this.target = new SnmpTarget(ip, port, community, community, version);
        this.session = new SnmpSession(target);
    }

    /**
     * Default constructor using default community "si2019", port 161, version SNMPv2.
     */
    public SnmpClient(String ip) throws IOException {
        this(ip, "si2019", 161, SnmpConst.SNMPV2);
    }

    /**
     * Sets mock mode for simulation testing. When enabled, all get methods
     * return simulated values instead of real SNMP requests.
     *
     * @param mode true to enable mock mode, false to disable
     */
    public static void setMockMode(boolean mode) {
        mockMode = mode;
        // Reset simulated values when enabling mock mode
        if (mode) {
            cpu5secValue = 50 + random.nextInt(30) - 15; // 35-65
            cpu1minValue = 45 + random.nextInt(30) - 15; // 30-60
            cpu5minValue = 40 + random.nextInt(30) - 15; // 25-55
            memoryUsedValue = 50 + random.nextInt(30); // 50-80
            memoryFreeValue = 100 - memoryUsedValue;
            memoryUsed2Value = 50 + random.nextInt(30); // 50-80
            memoryFree2Value = 100 - memoryUsed2Value;
        }
    }

    /**
     * Performs a SNMP GET request for the given OID and returns the raw response string.
     * In mock mode, returns a simulated response string.
     */
    public String getOid(String oid) throws IOException {
        if (mockMode) {
            return String.format(
                "\n1.3.6.1.2.1.25.3.2.1.5.%d\nSTRING: simulated_value_for_%s",
                random.nextInt(10) + 1, oid.substring(oid.length() - 3));
        }
        SnmpPdu pdu = session.snmpGetRequest(oid);
        return pdu.toString();
    }

    /**
     * Extract CPU utilization percentage from a SNMP GET response for CPU OIDs.
     * In mock mode, returns a simulated utilization value with gradual fluctuations.
     */
    public int extractCpuUtilization(String pduOutput) {
        if (mockMode) {
            // Gradual fluctuation: move +/- 0-5% from current value, with occasional larger swings
            int change = random.nextInt(11) - 5; // -5 to +5
            cpu5secValue += change;
            // Clamp to realistic range 15-85 with occasional spikes
            if (random.nextDouble() < 0.1) { // 10% chance of spike
                cpu5secValue = random.nextInt(55) + 15; // 15-69
            }
            cpu5secValue = Math.max(15, Math.min(85, cpu5secValue));
            return cpu5secValue;
        }
        String[] lines = pduOutput.split("\n");
        if (lines.length > 2) {
            String[] parts = lines[2].split(": ");
            if (parts.length > 1) {
                try {
                    return Integer.parseInt(parts[1]);
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        }
        return 0;
    }

    /**
     * Extract a string value from a SNMP GET response.
     * In mock mode, returns a simulated string value.
     */
    public String extractStringValue(String pduOutput) {
        if (mockMode) {
            return String.format("Pool-%s-Name", pduOutput.endsWith("2") ? "2" : "1");
        }
        String[] lines = pduOutput.split("\n");
        if (lines.length > 2) {
            String[] parts = lines[2].split(": ");
            if (parts.length > 1) {
                return parts[1];
            }
        }
        return "0";
    }

    /**
     * Get CPU 5-second utilization.
     * In mock mode, returns a simulated utilization value with gradual fluctuations between 15% and 85%.
     */
    public int getCpu5sec() throws IOException {
        if (mockMode) {
            // Additional gradual fluctuation for variety
            int change = random.nextInt(7) - 3; // -3 to +3
            cpu5secValue += change;
            cpu5secValue = Math.max(15, Math.min(85, cpu5secValue));
            // occasional spike
            if (random.nextDouble() < 0.05) {
                cpu5secValue = random.nextInt(40) + 50; // 50-89, but clamped below
                cpu5secValue = Math.max(15, Math.min(85, cpu5secValue));
            }
            return cpu5secValue;
        }
        String pduOutput = getOid(SnmpConfig.getOid5sec());
        return extractCpuUtilization(pduOutput);
    }

    /**
     * Get CPU 1-minute utilization.
     * In mock mode, returns a simulated utilization value.
     */
    public int getCpu1min() throws IOException {
        if (mockMode) {
            int change = random.nextInt(11) - 5; // -5 to +5
            cpu1minValue += change;
            cpu1minValue = Math.max(15, Math.min(85, cpu1minValue));
            if (random.nextDouble() < 0.1) {
                cpu1minValue = random.nextInt(55) + 15;
            }
            return cpu1minValue;
        }
        String pduOutput = getOid(SnmpConfig.getOid1min());
        return extractCpuUtilization(pduOutput);
    }

    /**
     * Get CPU 5-minute utilization.
     * In mock mode, returns a simulated utilization value.
     */
    public int getCpu5min() throws IOException {
        if (mockMode) {
            int change = random.nextInt(11) - 5; // -5 to +5
            cpu5minValue += change;
            cpu5minValue = Math.max(15, Math.min(85, cpu5minValue));
            if (random.nextDouble() < 0.1) {
                cpu5minValue = random.nextInt(55) + 15;
            }
            return cpu5minValue;
        }
        String pduOutput = getOid(SnmpConfig.getOid5min());
        return extractCpuUtilization(pduOutput);
    }

    /**
     * Get memory pool name.
     * In mock mode, returns a simulated pool name.
     */
    public String getMemoryName() throws IOException {
        if (mockMode) {
            return "pool-1";
        }
        String pduOutput = getOid(SnmpConfig.getOidname());
        return extractStringValue(pduOutput);
    }

    /**
     * Get memory pool used amount.
     * In mock mode, returns a simulated used amount string.
     */
    public String getMemoryUsed() throws IOException {
        if (mockMode) {
            // Simulate used memory percentage as string
            memoryUsedValue += random.nextInt(5) - 2; // -2 to +2
            memoryUsedValue = Math.max(10, Math.min(90, memoryUsedValue));
            return String.valueOf(memoryUsedValue);
        }
        String pduOutput = getOid(SnmpConfig.getOidused());
        return extractStringValue(pduOutput);
    }

    /**
     * Get memory pool free amount.
     * In mock mode, returns a simulated free amount string.
     */
    public String getMemoryFree() throws IOException {
        if (mockMode) {
            memoryFreeValue = 100 - memoryUsedValue;
            return String.valueOf(memoryFreeValue);
        }
        String pduOutput = getOid(SnmpConfig.getOidfree());
        return extractStringValue(pduOutput);
    }

    /**
     * Get second memory pool name (oidname2).
     * In mock mode, returns a simulated pool name.
     */
    public String getMemoryName2() throws IOException {
        if (mockMode) {
            return "pool-2";
        }
        String pduOutput = getOid(SnmpConfig.getOidname2());
        return extractStringValue(pduOutput);
    }

    /**
     * Get second memory pool used amount (oidused2).
     * In mock mode, returns a simulated used amount string.
     */
    public String getMemoryUsed2() throws IOException {
        if (mockMode) {
            memoryUsed2Value += random.nextInt(5) - 2; // -2 to +2
            memoryUsed2Value = Math.max(10, Math.min(90, memoryUsed2Value));
            return String.valueOf(memoryUsed2Value);
        }
        String pduOutput = getOid(SnmpConfig.getOidused2());
        return extractStringValue(pduOutput);
    }

    /**
     * Get second memory pool free amount (oidfree2).
     * In mock mode, returns a simulated free amount string.
     */
    public String getMemoryFree2() throws IOException {
        if (mockMode) {
            memoryFree2Value = 100 - memoryUsed2Value;
            return String.valueOf(memoryFree2Value);
        }
        String pduOutput = getOid(SnmpConfig.getOidfree2());
        return extractStringValue(pduOutput);
    }

    @Override
    public void close() {
        try {
            if (session != null) {
                session.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}