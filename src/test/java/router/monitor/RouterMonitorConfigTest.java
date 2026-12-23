package router.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.snmp4j.mp.SnmpConstants;

/**
 * Tests for loading config.properties (bundled resource + optional external override).
 */
class RouterMonitorConfigTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void resetMockMode() {
        SnmpClient.setMockMode(false);
    }

    @Test
    void bundledConfigIsLoadedAndEnablesMockMode() {
        Properties props = RouterMonitor.loadConfig(tempDir.resolve("does-not-exist.properties").toFile());

        assertEquals("true", props.getProperty("snmp.mock"));
        assertEquals("si2019", props.getProperty("snmp.community"));
        assertEquals("161", props.getProperty("snmp.port"));
        assertEquals("si2019", RouterMonitor.getSnmpCommunity());
        assertEquals(161, RouterMonitor.getSnmpPort());
        assertEquals(SnmpConstants.version2c, RouterMonitor.getSnmpVersion());
        assertTrue(SnmpClient.isMockMode());
    }

    @Test
    void bundledConfigContainsAllOids() {
        Properties props = RouterMonitor.loadConfig(null);

        assertEquals(SnmpConfig.OID_5SEC, props.getProperty("snmp.oid.cpu5sec"));
        assertEquals(SnmpConfig.OID_1MIN, props.getProperty("snmp.oid.cpu1min"));
        assertEquals(SnmpConfig.OID_5MIN, props.getProperty("snmp.oid.cpu5min"));
        assertEquals(SnmpConfig.OID_NAME, props.getProperty("snmp.oid.memoryname"));
        assertEquals(SnmpConfig.OID_USED, props.getProperty("snmp.oid.memoryused"));
        assertEquals(SnmpConfig.OID_FREE, props.getProperty("snmp.oid.memoryfree"));
        assertEquals(SnmpConfig.OID_NAME2, props.getProperty("snmp.oid.memoryname2"));
        assertEquals(SnmpConfig.OID_USED2, props.getProperty("snmp.oid.memoryused2"));
        assertEquals(SnmpConfig.OID_FREE2, props.getProperty("snmp.oid.memoryfree2"));
    }

    @Test
    void externalFileOverridesBundledValues() throws Exception {
        File external = writeConfig("snmp.mock=false\nsnmp.community=private\nsnmp.port=1161\nsnmp.version=1\n");

        Properties props = RouterMonitor.loadConfig(external);

        assertFalse(SnmpClient.isMockMode());
        assertEquals("private", props.getProperty("snmp.community"));
        assertEquals("private", RouterMonitor.getSnmpCommunity());
        assertEquals(1161, RouterMonitor.getSnmpPort());
        assertEquals(SnmpConstants.version1, RouterMonitor.getSnmpVersion());
    }

    @Test
    void mockValueIsCaseInsensitiveAndTrimmed() throws Exception {
        RouterMonitor.loadConfig(writeConfig("snmp.mock=TRUE   \n"));
        assertTrue(SnmpClient.isMockMode());
    }

    @Test
    void unknownMockValueDisablesMockMode() throws Exception {
        SnmpClient.setMockMode(true);
        RouterMonitor.loadConfig(writeConfig("snmp.mock=yes\n"));
        assertFalse(SnmpClient.isMockMode());
    }

    private File writeConfig(String content) throws Exception {
        Path file = tempDir.resolve("config.properties");
        Files.writeString(file, content);
        return file.toFile();
    }
}
