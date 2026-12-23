package router.monitor;

import java.io.IOException;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.snmp4j.CommunityTarget;
import org.snmp4j.PDU;
import org.snmp4j.Snmp;
import org.snmp4j.TransportMapping;
import org.snmp4j.event.ResponseEvent;
import org.snmp4j.mp.SnmpConstants;
import org.snmp4j.smi.Address;
import org.snmp4j.smi.GenericAddress;
import org.snmp4j.smi.OID;
import org.snmp4j.smi.OctetString;
import org.snmp4j.smi.UdpAddress;
import org.snmp4j.smi.VariableBinding;
import org.snmp4j.transport.DefaultUdpTransportMapping;

/**
 * Encapsulates SNMP client operations for router monitoring using SNMP4J.
 * Handles connection, GET requests, and parsing of SNMP responses.
 * Supports mock/simulation mode for testing without a real SNMP router.
 */
public class SnmpClient implements AutoCloseable {
    private static final Logger LOG = Logger.getLogger(SnmpClient.class.getName());

    private final CommunityTarget<Address> target;
    private Snmp snmp;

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
     * @param ip        Router IP address
     * @param community SNMP community string
     * @param port      SNMP port (default 161)
     * @param version   SNMP version (SnmpConstants.version1, version2c, version3)
     * @throws IOException if target address is invalid or transport initialization fails
     */
    public SnmpClient(String ip, String community, int port, int version) throws IOException {
        Address targetAddress = GenericAddress.parse("udp:" + ip + "/" + port);
        if (targetAddress == null) {
            throw new IOException("Invalid SNMP target address: " + ip + ":" + port);
        }
        this.target = new CommunityTarget<>();
        this.target.setCommunity(new OctetString(community));
        this.target.setAddress(targetAddress);
        this.target.setRetries(2);
        this.target.setTimeout(1500);
        this.target.setVersion(version);

        if (!mockMode) {
            ensureSession();
        }
    }

    /**
     * Default constructor using default community "si2019", port 161, version SNMPv2c.
     */
    public SnmpClient(String ip) throws IOException {
        this(ip, "si2019", SnmpConfig.DEFAULT_PORT, SnmpConfig.DEFAULT_VERSION);
    }

    private void ensureSession() throws IOException {
        if (this.snmp == null) {
            TransportMapping<UdpAddress> transport = new DefaultUdpTransportMapping();
            this.snmp = new Snmp(transport);
            transport.listen();
        }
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
     * Performs an SNMP GET request for the given OID and returns the value string.
     * In mock mode, returns a simulated response string.
     */
    public String getOid(String oid) throws IOException {
        if (mockMode) {
            return String.format(
                "\n1.3.6.1.2.1.25.3.2.1.5.%d\nSTRING: simulated_value_for_%s",
                random.nextInt(10) + 1, oid.substring(oid.length() - 3));
        }
        ensureSession();
        PDU pdu = new PDU();
        pdu.add(new VariableBinding(new OID(oid)));
        pdu.setType(PDU.GET);

        ResponseEvent<Address> event = snmp.get(pdu, target);
        if (event == null || event.getResponse() == null) {
            throw new IOException("SNMP request timed out for OID: " + oid);
        }
        PDU response = event.getResponse();
        if (response.getErrorStatus() != PDU.noError) {
            throw new IOException("SNMP error for OID " + oid + ": " + response.getErrorStatusText());
        }
        VariableBinding vb = response.get(0);
        if (vb == null || vb.isException()) {
            throw new IOException("SNMP variable error for OID " + oid + ": "
                    + (vb != null ? vb.toValueString() : "empty response"));
        }
        return vb.toValueString();
    }

    /**
     * Extract CPU utilization percentage from an SNMP GET response value.
     * In mock mode, returns a simulated utilization value with gradual fluctuations.
     */
    public int extractCpuUtilization(String value) {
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
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Extract a string value from an SNMP GET response value.
     * In mock mode, returns a simulated string value.
     */
    public String extractStringValue(String value) {
        if (mockMode) {
            return String.format("Pool-%s-Name", value != null && value.endsWith("2") ? "2" : "1");
        }
        if (value == null || value.isBlank()) {
            return "0";
        }
        return value.trim();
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
        String rawValue = getOid(SnmpConfig.getOid5sec());
        return extractCpuUtilization(rawValue);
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
        String rawValue = getOid(SnmpConfig.getOid1min());
        return extractCpuUtilization(rawValue);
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
        String rawValue = getOid(SnmpConfig.getOid5min());
        return extractCpuUtilization(rawValue);
    }

    /**
     * Get memory pool name.
     * In mock mode, returns a simulated pool name.
     */
    public String getMemoryName() throws IOException {
        if (mockMode) {
            return "pool-1";
        }
        String rawValue = getOid(SnmpConfig.getOidname());
        return extractStringValue(rawValue);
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
        String rawValue = getOid(SnmpConfig.getOidused());
        return extractStringValue(rawValue);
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
        String rawValue = getOid(SnmpConfig.getOidfree());
        return extractStringValue(rawValue);
    }

    /**
     * Get second memory pool name (oidname2).
     * In mock mode, returns a simulated pool name.
     */
    public String getMemoryName2() throws IOException {
        if (mockMode) {
            return "pool-2";
        }
        String rawValue = getOid(SnmpConfig.getOidname2());
        return extractStringValue(rawValue);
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
        String rawValue = getOid(SnmpConfig.getOidused2());
        return extractStringValue(rawValue);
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
        String rawValue = getOid(SnmpConfig.getOidfree2());
        return extractStringValue(rawValue);
    }

    @Override
    public void close() {
        if (snmp != null) {
            try {
                snmp.close();
            } catch (IOException e) {
                LOG.log(Level.WARNING, "Error closing SNMP session", e);
            } finally {
                snmp = null;
            }
        }
    }
}
