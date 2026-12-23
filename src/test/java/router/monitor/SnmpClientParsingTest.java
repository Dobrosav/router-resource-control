package router.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for parsing SNMP4J variable value strings (real mode, no router needed).
 */
class SnmpClientParsingTest {

    private SnmpClient client;

    @BeforeEach
    void setUp() throws Exception {
        SnmpClient.setMockMode(false);
        client = new SnmpClient("127.0.0.1");
    }

    @AfterEach
    void tearDown() {
        client.close();
        SnmpClient.setMockMode(false);
    }

    @Test
    void extractsCpuUtilizationFromValue() {
        assertEquals(42, client.extractCpuUtilization("42"));
        assertEquals(42, client.extractCpuUtilization("  42  "));
    }

    @Test
    void cpuUtilizationIsZeroWhenValueIsNotANumber() {
        assertEquals(0, client.extractCpuUtilization("abc"));
    }

    @Test
    void cpuUtilizationIsZeroForNullOrBlankValue() {
        assertEquals(0, client.extractCpuUtilization(null));
        assertEquals(0, client.extractCpuUtilization(""));
        assertEquals(0, client.extractCpuUtilization("   "));
    }

    @Test
    void extractsStringValueFromResponse() {
        assertEquals("Processor", client.extractStringValue("Processor"));
        assertEquals("Processor", client.extractStringValue("  Processor  "));
    }

    @Test
    void extractsNumericStringValueFromResponse() {
        assertEquals("123456", client.extractStringValue("123456"));
    }

    @Test
    void stringValueIsZeroForNullOrBlankValue() {
        assertEquals("0", client.extractStringValue(null));
        assertEquals("0", client.extractStringValue(""));
        assertEquals("0", client.extractStringValue("   "));
    }
}
