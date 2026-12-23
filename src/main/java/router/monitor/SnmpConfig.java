package router.monitor;

import com.ireasoning.protocol.snmp.SnmpConst;

/**
 * Holds SNMP configuration parameters.
 * Can be loaded from a properties file or use defaults.
 */
public class SnmpConfig {
    // Default OIDs for router CPU/memory monitoring
    public static final String OID_5SEC = ".1.3.6.1.4.1.9.9.109.1.1.1.1.3.1";
    public static final String OID_1MIN = ".1.3.6.1.4.1.9.9.109.1.1.1.1.4.1";
    public static final String OID_5MIN = ".1.3.6.1.4.1.9.9.109.1.1.1.1.5.1";
    public static final String OID_NAME = ".1.3.6.1.4.1.9.9.48.1.1.1.2.1";
    public static final String OID_USED = ".1.3.6.1.4.1.9.9.48.1.1.1.5.1";
    public static final String OID_FREE = ".1.3.6.1.4.1.9.9.48.1.1.1.6.1";
    public static final String OID_NAME2 = ".1.3.6.1.4.1.9.9.48.1.1.1.2.2";
    public static final String OID_USED2 = ".1.3.6.1.4.1.9.9.48.1.1.1.5.2";
    public static final String OID_FREE2 = ".1.3.6.1.4.1.9.9.48.1.1.1.6.2";

    // SNMP connection defaults
    public static final String DEFAULT_COMMUNITY = "public";
    public static final int DEFAULT_PORT = 161;
    public static final int DEFAULT_VERSION = SnmpConst.SNMPV2;

    // Refresh interval in seconds
    public static final int DEFAULT_REFRESH_INTERVAL = 5;

    // Mock mode setting
    public static final boolean SNMP_MOCK_DEFAULT = true;

    // Load from properties file (can be extended)
    public static String getOid5sec() { return OID_5SEC; }
    public static String getOid1min() { return OID_1MIN; }
    public static String getOid5min() { return OID_5MIN; }
    public static String getOidname() { return OID_NAME; }
    public static String getOidused() { return OID_USED; }
    public static String getOidfree() { return OID_FREE; }
    public static String getOidname2() { return OID_NAME2; }
    public static String getOidused2() { return OID_USED2; }
    public static String getOidfree2() { return OID_FREE2; }

    public static int getDefaultRefreshInterval() { return DEFAULT_REFRESH_INTERVAL; }
    public static String getDefaultCommunity() { return DEFAULT_COMMUNITY; }
    public static int getDefaultPort() { return DEFAULT_PORT; }
}