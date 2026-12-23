package router.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for parsing SNMP GET responses (real mode, no router needed - parsing is pure string work).
 * Expected response format: line 0 empty, line 1 OID, line 2 "TYPE: value".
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
    void extractsCpuUtilizationFromResponse() {
        String pdu = "\n.1.3.6.1.4.1.9.9.109.1.1.1.1.3.1\nINTEGER: 42";
        assertEquals(42, client.extractCpuUtilization(pdu));
    }

    @Test
    void cpuUtilizationIsZeroWhenValueIsNotANumber() {
        String pdu = "\n.1.3.6.1.4.1.9.9.109.1.1.1.1.3.1\nSTRING: abc";
        assertEquals(0, client.extractCpuUtilization(pdu));
    }

    @Test
    void cpuUtilizationIsZeroForTooShortResponse() {
        assertEquals(0, client.extractCpuUtilization(""));
        assertEquals(0, client.extractCpuUtilization("\n.1.3.6.1"));
    }

    @Test
    void cpuUtilizationIsZeroWhenValueLineHasNoSeparator() {
        assertEquals(0, client.extractCpuUtilization("\n.1.3.6.1\nno separator here"));
    }

    @Test
    void extractsStringValueFromResponse() {
        String pdu = "\n.1.3.6.1.4.1.9.9.48.1.1.1.2.1\nSTRING: Processor";
        assertEquals("Processor", client.extractStringValue(pdu));
    }

    @Test
    void extractsNumericStringValueFromResponse() {
        String pdu = "\n.1.3.6.1.4.1.9.9.48.1.1.1.5.1\nGauge32: 123456";
        assertEquals("123456", client.extractStringValue(pdu));
    }

    @Test
    void stringValueIsZeroForMalformedResponse() {
        assertEquals("0", client.extractStringValue(""));
        assertEquals("0", client.extractStringValue("\n.1.3.6.1\nno separator here"));
    }
}
