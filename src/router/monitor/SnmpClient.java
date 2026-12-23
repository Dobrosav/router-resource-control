package router.monitor;

import com.ireasoning.protocol.snmp.*;
import java.io.IOException;

/**
 * Encapsulates SNMP client operations for router monitoring.
 * Handles connection, get requests, and parsing of SNMP responses.
 */
public class SnmpClient implements AutoCloseable {
    private final SnmpTarget target;
    private final SnmpSession session;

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
     * Perform a SNMP GET request for the given OID and return the raw response string.
     */
    public String getOid(String oid) throws IOException {
        SnmpPdu pdu = session.snmpGetRequest(oid);
        return pdu.toString();
    }

    /**
     * Extract CPU utilization percentage from a SNMP GET response for CPU OIDs.
     * Parses the multi-line string output and returns the integer value.
     */
    public int extractCpuUtilization(String pduOutput) {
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
     */
    public String extractStringValue(String pduOutput) {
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
     */
    public int getCpu5sec() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOid5sec());
        return extractCpuUtilization(pduOutput);
    }

    /**
     * Get CPU 1-minute utilization.
     */
    public int getCpu1min() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOid1min());
        return extractCpuUtilization(pduOutput);
    }

    /**
     * Get CPU 5-minute utilization.
     */
    public int getCpu5min() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOid5min());
        return extractCpuUtilization(pduOutput);
    }

    /**
     * Get memory pool name.
     */
    public String getMemoryName() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOidname());
        return extractStringValue(pduOutput);
    }

    /**
     * Get memory pool used amount.
     */
    public String getMemoryUsed() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOidused());
        return extractStringValue(pduOutput);
    }

    /**
     * Get memory pool free amount.
     */
    public String getMemoryFree() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOidfree());
        return extractStringValue(pduOutput);
    }

    /**
     * Get second memory pool name (oidname2).
     */
    public String getMemoryName2() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOidname2());
        return extractStringValue(pduOutput);
    }

    /**
     * Get second memory pool used amount (oidused2).
     */
    public String getMemoryUsed2() throws IOException {
        String pduOutput = getOid(SnmpConfig.getOidused2());
        return extractStringValue(pduOutput);
    }

    /**
     * Get second memory pool free amount (oidfree2).
     */
    public String getMemoryFree2() throws IOException {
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