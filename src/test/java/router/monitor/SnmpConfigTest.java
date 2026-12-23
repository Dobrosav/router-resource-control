package router.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.HashSet;

import org.junit.jupiter.api.Test;
import org.snmp4j.mp.SnmpConstants;

class SnmpConfigTest {

    private static final List<String> ALL_OIDS = List.of(
            SnmpConfig.getOid5sec(), SnmpConfig.getOid1min(), SnmpConfig.getOid5min(),
            SnmpConfig.getOidname(), SnmpConfig.getOidused(), SnmpConfig.getOidfree(),
            SnmpConfig.getOidname2(), SnmpConfig.getOidused2(), SnmpConfig.getOidfree2());

    @Test
    void oidsAreWellFormed() {
        for (String oid : ALL_OIDS) {
            assertTrue(oid.matches("(\\.\\d+)+"), "malformed OID: " + oid);
        }
    }

    @Test
    void oidsAreUnique() {
        Set<String> unique = new HashSet<>(ALL_OIDS);
        assertEquals(ALL_OIDS.size(), unique.size(), "duplicate OIDs: " + ALL_OIDS);
    }

    @Test
    void cpuOidsAreUnderCiscoProcessMib() {
        String ciscoCpuTable = ".1.3.6.1.4.1.9.9.109.";
        assertTrue(SnmpConfig.getOid5sec().startsWith(ciscoCpuTable));
        assertTrue(SnmpConfig.getOid1min().startsWith(ciscoCpuTable));
        assertTrue(SnmpConfig.getOid5min().startsWith(ciscoCpuTable));
    }

    @Test
    void defaults() {
        assertEquals(161, SnmpConfig.getDefaultPort());
        assertEquals(SnmpConstants.version2c, SnmpConfig.DEFAULT_VERSION);
        assertTrue(SnmpConfig.getDefaultRefreshInterval() > 0);
    }
}
