package router.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.snmp4j.CommandResponder;
import org.snmp4j.CommandResponderEvent;
import org.snmp4j.PDU;
import org.snmp4j.Snmp;
import org.snmp4j.TransportMapping;
import org.snmp4j.mp.SnmpConstants;
import org.snmp4j.mp.StatusInformation;
import org.snmp4j.smi.Address;
import org.snmp4j.smi.Gauge32;
import org.snmp4j.smi.Integer32;
import org.snmp4j.smi.Null;
import org.snmp4j.smi.OID;
import org.snmp4j.smi.OctetString;
import org.snmp4j.smi.UdpAddress;
import org.snmp4j.smi.Variable;
import org.snmp4j.smi.VariableBinding;
import org.snmp4j.transport.DefaultUdpTransportMapping;

/**
 * Integration test verifying real SNMPv2c UDP requests/responses via SNMP4J
 * against an in-process localhost responder.
 */
class SnmpClientSnmp4jIntegrationTest {

    private Snmp server;
    private SnmpClient client;

    @BeforeEach
    void setUp() throws Exception {
        SnmpClient.setMockMode(false);

        Map<OID, Variable> mib = new HashMap<>();
        mib.put(new OID(SnmpConfig.OID_5SEC), new Integer32(23));
        mib.put(new OID(SnmpConfig.OID_1MIN), new Integer32(31));
        mib.put(new OID(SnmpConfig.OID_5MIN), new Integer32(45));
        mib.put(new OID(SnmpConfig.OID_NAME), new OctetString("Processor"));
        mib.put(new OID(SnmpConfig.OID_USED), new Gauge32(64000));
        mib.put(new OID(SnmpConfig.OID_FREE), new Gauge32(36000));
        mib.put(new OID(SnmpConfig.OID_NAME2), new OctetString("I/O"));
        mib.put(new OID(SnmpConfig.OID_USED2), new Gauge32(12000));
        mib.put(new OID(SnmpConfig.OID_FREE2), new Gauge32(28000));

        TransportMapping<UdpAddress> serverTransport =
                new DefaultUdpTransportMapping(new UdpAddress("127.0.0.1/0"));
        server = new Snmp(serverTransport);
        server.addCommandResponder(new CommandResponder() {
            @Override
            public <A extends Address> void processPdu(CommandResponderEvent<A> event) {
                PDU request = event.getPDU();
                if (request == null) {
                    return;
                }
                PDU response = new PDU();
                response.setType(PDU.RESPONSE);
                response.setRequestID(request.getRequestID());
                for (VariableBinding vb : request.getVariableBindings()) {
                    Variable value = mib.getOrDefault(vb.getOid(), Null.noSuchObject);
                    response.add(new VariableBinding(vb.getOid(), value));
                }
                try {
                    event.getMessageDispatcher().returnResponsePdu(
                            event.getMessageProcessingModel(),
                            event.getSecurityModel(),
                            event.getSecurityName(),
                            event.getSecurityLevel(),
                            response,
                            event.getMaxSizeResponsePDU(),
                            event.getStateReference(),
                            new StatusInformation());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        });
        serverTransport.listen();

        int port = serverTransport.getListenAddress().getPort();
        client = new SnmpClient("127.0.0.1", "si2019", port, SnmpConstants.version2c);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (client != null) {
            client.close();
        }
        if (server != null) {
            server.close();
        }
        SnmpClient.setMockMode(false);
    }

    @Test
    void readsCpuMetricsOverSnmpV2c() throws Exception {
        assertEquals(23, client.getCpu5sec());
        assertEquals(31, client.getCpu1min());
        assertEquals(45, client.getCpu5min());
    }

    @Test
    void readsMemoryPoolMetricsOverSnmpV2c() throws Exception {
        assertEquals("Processor", client.getMemoryName());
        assertEquals("64000", client.getMemoryUsed());
        assertEquals("36000", client.getMemoryFree());
        assertEquals("I/O", client.getMemoryName2());
        assertEquals("12000", client.getMemoryUsed2());
        assertEquals("28000", client.getMemoryFree2());
    }

    @Test
    void throwsIOExceptionForUnknownOid() {
        assertThrows(IOException.class, () -> client.getOid(".1.3.6.1.4.1.99999.1"));
    }
}
