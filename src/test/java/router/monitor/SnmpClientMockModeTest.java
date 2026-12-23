package router.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/**
 * Tests for the simulated (mock) SNMP values.
 */
class SnmpClientMockModeTest {

    private static final int ITERATIONS = 500;

    private SnmpClient client;

    @BeforeEach
    void setUp() throws Exception {
        SnmpClient.setMockMode(true);
        client = new SnmpClient("127.0.0.1");
    }

    @AfterEach
    void tearDown() {
        client.close();
        SnmpClient.setMockMode(false);
    }

    @Test
    void mockModeFlagCanBeToggled() {
        assertTrue(SnmpClient.isMockMode());
        SnmpClient.setMockMode(false);
        assertFalse(SnmpClient.isMockMode());
    }

    @Test
    void cpuValuesStayWithinRealisticRange() throws Exception {
        for (int i = 0; i < ITERATIONS; i++) {
            assertInRange(client.getCpu5sec(), 15, 85, "cpu5sec");
            assertInRange(client.getCpu1min(), 15, 85, "cpu1min");
            assertInRange(client.getCpu5min(), 15, 85, "cpu5min");
            assertInRange(client.extractCpuUtilization("ignored"), 15, 85, "extractCpuUtilization");
        }
    }

    @RepeatedTest(5)
    void memoryUsedAndFreeAlwaysAddUpTo100() throws Exception {
        for (int i = 0; i < ITERATIONS; i++) {
            int used = Integer.parseInt(client.getMemoryUsed());
            int free = Integer.parseInt(client.getMemoryFree());
            assertInRange(used, 10, 90, "memoryUsed");
            assertEquals(100, used + free, "pool 1 used + free");

            int used2 = Integer.parseInt(client.getMemoryUsed2());
            int free2 = Integer.parseInt(client.getMemoryFree2());
            assertInRange(used2, 10, 90, "memoryUsed2");
            assertEquals(100, used2 + free2, "pool 2 used + free");
        }
    }

    @Test
    void memoryPoolNamesAreSimulated() throws Exception {
        assertEquals("pool-1", client.getMemoryName());
        assertEquals("pool-2", client.getMemoryName2());
    }

    @Test
    void getOidReturnsSimulatedResponseWithoutNetwork() throws Exception {
        String response = client.getOid(SnmpConfig.OID_5SEC);
        assertTrue(response.contains("simulated_value_for_"), response);
        // Same 3-line shape as a real response, so the parser can handle it
        assertEquals(3, response.split("\n").length);
    }

    @Test
    void extractStringValueDistinguishesPools() {
        assertEquals("Pool-1-Name", client.extractStringValue("something.1"));
        assertEquals("Pool-2-Name", client.extractStringValue("something.2"));
    }

    private static void assertInRange(int value, int min, int max, String what) {
        assertTrue(value >= min && value <= max,
                what + " = " + value + " is outside [" + min + ", " + max + "]");
    }
}
