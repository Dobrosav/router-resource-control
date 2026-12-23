package router.monitor;

import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.JLabel;
import javax.swing.JTextPane;
import java.awt.Label;
import javax.swing.JButton;
import java.awt.event.ActionListener;
import javax.swing.SwingUtilities;
import javax.swing.JTable;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Dimension;

import org.jfree.*;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.snmp4j.mp.SnmpConstants;
import javax.swing.JTree;

public class RouterMonitor {
    private static final Logger LOG = Logger.getLogger(RouterMonitor.class.getName());

    // Refresh interval in seconds
    private int refreshInterval = 5;

    // SNMP connection settings loaded from config.properties
    private static String snmpCommunity = "si2019";
    private static int snmpPort = SnmpConfig.DEFAULT_PORT;
    private static int snmpVersion = SnmpConfig.DEFAULT_VERSION;

    static String getSnmpCommunity() { return snmpCommunity; }
    static int getSnmpPort() { return snmpPort; }
    static int getSnmpVersion() { return snmpVersion; }

    // UI components
    private JFrame frame;
    private JTextField ipField;
    private JTextField intervalField;
    private JButton btnStart;
    private JButton btnStop;
    private JLabel lblName;
    private JLabel lblFree;
    private JLabel lblUsed;
    private JLabel lblName2;
    private JLabel lblFree2;
    private JLabel lblUsed2;

    // Chart data
    private XYSeries series5sec = new XYSeries("CPU 5sec", true, false);
    private XYSeries series1min = new XYSeries("CPU 1min", true, false);
    private XYSeries series5min = new XYSeries("CPU 5min", true, false);
    private XYSeriesCollection dataset;
    private JFreeChart chart;
    private ChartPanel chartPanel;

    // SNMP client instance
    private SnmpClient snmpClient;
    private Thread monitorThread;
    private volatile boolean running = false;
    private int timeCounter = 0;

    public static void main(String[] args) {
        // Load configuration
        loadConfig();

        // Run UI creation on the Event Dispatch Thread
        EventQueue.invokeLater(() -> {
            try {
                RouterMonitor monitor = new RouterMonitor();
                monitor.showFrame();
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Failed to start RouterMonitor", e);
                // Show error dialog could go here
            }
        });
    }

    /**
     * Loads configuration: first the config.properties bundled in the jar,
     * then (if present) ./config.properties from the working directory, which overrides it.
     * Sets global mock mode flag if snmp.mock=true.
     */
    private static void loadConfig() {
        loadConfig(new File("config.properties"));
    }

    /**
     * Loads the bundled config, applies overrides from {@code external} (if it exists)
     * and sets mock mode accordingly. Package-private for testing.
     *
     * @return the merged properties (empty if no config was found)
     */
    static Properties loadConfig(File external) {
        snmpCommunity = "si2019";
        snmpPort = SnmpConfig.DEFAULT_PORT;
        snmpVersion = SnmpConfig.DEFAULT_VERSION;

        Properties props = new Properties();
        try (InputStream in = RouterMonitor.class.getResourceAsStream("/config.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not read bundled config.properties", e);
        }
        if (external != null && external.isFile()) {
            try (FileInputStream fis = new FileInputStream(external)) {
                props.load(fis);
                LOG.info("Loaded overrides from " + external.getAbsolutePath());
            } catch (IOException e) {
                LOG.log(Level.WARNING, "Could not read " + external.getAbsolutePath(), e);
            }
        }
        if (props.isEmpty()) {
            // no config found, use defaults (mock mode off)
            LOG.warning("No config.properties found, using default SNMP mode");
            return props;
        }
        String community = props.getProperty("snmp.community");
        if (community != null && !community.isBlank()) {
            snmpCommunity = community.trim();
        }
        String portProp = props.getProperty("snmp.port");
        if (portProp != null && !portProp.isBlank()) {
            try {
                int parsedPort = Integer.parseInt(portProp.trim());
                if (parsedPort >= 1 && parsedPort <= 65535) {
                    snmpPort = parsedPort;
                } else {
                    LOG.warning("Invalid snmp.port out of range: " + portProp + ", using default " + snmpPort);
                }
            } catch (NumberFormatException e) {
                LOG.warning("Invalid snmp.port value: " + portProp + ", using default " + snmpPort);
            }
        }
        String versionProp = props.getProperty("snmp.version");
        if (versionProp != null && !versionProp.isBlank()) {
            String v = versionProp.trim();
            if ("1".equals(v)) {
                snmpVersion = SnmpConstants.version1;
            } else if ("2c".equalsIgnoreCase(v)) {
                snmpVersion = SnmpConstants.version2c;
            } else {
                LOG.warning("Unsupported snmp.version: " + versionProp + ", using default SNMPv2c");
                snmpVersion = SnmpConfig.DEFAULT_VERSION;
            }
        }

        String mockMode = props.getProperty("snmp.mock");
        if ("true".equalsIgnoreCase(mockMode != null ? mockMode.trim() : null)) {
            SnmpClient.setMockMode(true);
            LOG.info("Mock mode enabled from config.properties");
        } else {
            SnmpClient.setMockMode(false);
            LOG.info("Mock mode disabled from config.properties");
        }
        return props;
    }

    public void showFrame() {
        String title = "Router Resource Monitor";
        if (SnmpClient.isMockMode()) {
            title += " [MOCK MODE]";
        }
        frame = new JFrame(title);
        frame.setSize(800, 610);
        frame.setMinimumSize(new Dimension(680, 460));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 16, 16));
        frame.setContentPane(root);

        JPanel topPanel = new JPanel(new BorderLayout(0, 8));

        // Controls row
        JPanel controlsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        controlsPanel.add(new JLabel("IP adresa:"));

        ipField = new JTextField("192.168.1.1", 14);
        controlsPanel.add(ipField);

        controlsPanel.add(new JLabel("Interval (s):"));

        intervalField = new JTextField("5", 4);
        controlsPanel.add(intervalField);

        btnStart = new JButton("Pokreni praćenje");
        btnStart.addActionListener(e -> startMonitoring());
        controlsPanel.add(btnStart);

        btnStop = new JButton("Zaustavi");
        btnStop.setEnabled(false);
        btnStop.addActionListener(e -> stopMonitoring());
        controlsPanel.add(btnStop);

        topPanel.add(controlsPanel, BorderLayout.NORTH);

        // Memory pools panel (2 rows x 5 columns, left-aligned)
        JPanel memoryPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 4, 4, 14);

        lblName = new JLabel("Ime pool-a");
        lblName.setPreferredSize(new Dimension(130, 22));
        lblFree = new JLabel("0");
        lblFree.setPreferredSize(new Dimension(110, 22));
        lblUsed = new JLabel("0");
        lblUsed.setPreferredSize(new Dimension(110, 22));

        lblName2 = new JLabel("Ime pool-a 2");
        lblName2.setPreferredSize(new Dimension(130, 22));
        lblFree2 = new JLabel("0");
        lblFree2.setPreferredSize(new Dimension(110, 22));
        lblUsed2 = new JLabel("0");
        lblUsed2.setPreferredSize(new Dimension(110, 22));

        gbc.gridy = 0;
        gbc.gridx = 0; memoryPanel.add(lblName, gbc);
        gbc.gridx = 1; memoryPanel.add(new JLabel("Slobodno:"), gbc);
        gbc.gridx = 2; memoryPanel.add(lblFree, gbc);
        gbc.gridx = 3; memoryPanel.add(new JLabel("Zauzeto:"), gbc);
        gbc.gridx = 4; memoryPanel.add(lblUsed, gbc);

        gbc.gridy = 1;
        gbc.gridx = 0; memoryPanel.add(lblName2, gbc);
        gbc.gridx = 1; memoryPanel.add(new JLabel("Slobodno:"), gbc);
        gbc.gridx = 2; memoryPanel.add(lblFree2, gbc);
        gbc.gridx = 3; memoryPanel.add(new JLabel("Zauzeto:"), gbc);
        gbc.gridx = 4; memoryPanel.add(lblUsed2, gbc);

        JPanel memoryWrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        memoryWrapper.add(memoryPanel);
        topPanel.add(memoryWrapper, BorderLayout.CENTER);

        root.add(topPanel, BorderLayout.NORTH);

        // Chart
        series5sec.setMaximumItemCount(100);
        series1min.setMaximumItemCount(100);
        series5min.setMaximumItemCount(100);

        dataset = new XYSeriesCollection();
        dataset.addSeries(series5sec);
        dataset.addSeries(series1min);
        dataset.addSeries(series5min);

        chart = ChartFactory.createXYLineChart(
                "CPU Utilization",
                "Vreme (sekundi)",
                "Vrednost (%)",
                dataset,
                PlotOrientation.VERTICAL,
                true, true, false);

        chartPanel = new ChartPanel(chart);
        chartPanel.setMouseWheelEnabled(true);
        root.add(chartPanel, BorderLayout.CENTER);

        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void startMonitoring() {
        if (running || (monitorThread != null && monitorThread.isAlive())) {
            stopMonitoring();
        }

        String ip = ipField.getText().trim();
        try {
            refreshInterval = Integer.parseInt(intervalField.getText().trim());
            if (refreshInterval < 1) refreshInterval = 1;
        } catch (NumberFormatException e) {
            refreshInterval = 5;
            showError("Invalid interval, using default: 5s");
        }

        if (ip.isEmpty()) {
            ip = "192.168.1.1"; // default for demo
            showError("No IP address set, using default");
        }

        // Clear previous chart data and reset counter
        series5sec.clear();
        series1min.clear();
        series5min.clear();
        timeCounter = 0;

        // Create SNMP client
        final SnmpClient client;
        try {
            client = new SnmpClient(ip, snmpCommunity, snmpPort, snmpVersion);
            this.snmpClient = client;
            LOG.info("SNMP client created for " + ip + ":" + snmpPort);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Failed to create SNMP client for IP: " + ip, e);
            showError("Cannot connect to SNMP device: " + e.getMessage());
            return;
        }

        running = true;
        if (btnStart != null) btnStart.setEnabled(false);
        if (btnStop != null) btnStop.setEnabled(true);

        // Start monitoring thread
        monitorThread = new Thread(() -> {
            try {
                monitoringLoop(client);
            } catch (IOException ex) {
                LOG.log(Level.SEVERE, "Monitoring loop error", ex);
                SwingUtilities.invokeLater(() -> {
                    updateLabel(lblFree, "SNMP Error");
                    updateLabel(lblUsed, "SNMP Error");
                    updateLabel(lblName2, "Error");
                    updateLabel(lblFree2, "0");
                    updateLabel(lblUsed2, "0");
                });
            } finally {
                SwingUtilities.invokeLater(() -> {
                    if (!running) {
                        if (btnStart != null) btnStart.setEnabled(true);
                        if (btnStop != null) btnStop.setEnabled(false);
                    }
                });
            }
        });
        monitorThread.setDaemon(true);
        monitorThread.start();
    }

    private void monitoringLoop(SnmpClient client) throws IOException {
        int consecutiveErrors = 0;

        while (running) {
            try {
                // Get CPU metrics
                int cpu5sec = client.getCpu5sec();
                int cpu1min = client.getCpu1min();
                int cpu5min = client.getCpu5min();

                // Get memory metrics for first pool
                String memName = client.getMemoryName();
                String memUsed = client.getMemoryUsed();
                String memFree = client.getMemoryFree();

                // Get memory metrics for second pool
                String memName2 = client.getMemoryName2();
                String memUsed2 = client.getMemoryUsed2();
                String memFree2 = client.getMemoryFree2();

                // Reset error counter on success
                consecutiveErrors = 0;

                final int x = timeCounter++;
                SwingUtilities.invokeLater(() -> {
                    series5sec.addOrUpdate(x, cpu5sec);
                    series1min.addOrUpdate(x, cpu1min);
                    series5min.addOrUpdate(x, cpu5min);

                    updateLabel(lblName, memName != null ? memName : "N/A");
                    updateLabel(lblFree, memFree != null ? memFree : "0");
                    updateLabel(lblUsed, memUsed != null ? memUsed : "0");

                    updateLabel(lblName2, memName2 != null ? memName2 : "N/A");
                    updateLabel(lblFree2, memFree2 != null ? memFree2 : "0");
                    updateLabel(lblUsed2, memUsed2 != null ? memUsed2 : "0");
                });

                // Sleep until next refresh
                Thread.sleep(refreshInterval * 1000L);

            } catch (IOException e) {
                LOG.log(Level.WARNING, "IO error in monitoring loop", e);
                consecutiveErrors++;
                if (consecutiveErrors > 3) {
                    // Too many errors, stop monitoring
                    final int errorCount = consecutiveErrors;
                    SwingUtilities.invokeLater(() -> showError("Lost connection after " + errorCount + " errors"));
                    running = false;
                }
                try {
                    Thread.sleep(5000); // wait before retry
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    LOG.log(Level.INFO, "Monitoring thread interrupted");
                    break;
                }
            } catch (InterruptedException e) {
                LOG.log(Level.INFO, "Monitoring loop interrupted normally");
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void stopMonitoring() {
        running = false;
        if (monitorThread != null) {
            monitorThread.interrupt();
            monitorThread = null;
        }
        if (snmpClient != null) {
            snmpClient.close();
            snmpClient = null;
        }
        // Reset UI on EDT (keep chart visible until next start)
        SwingUtilities.invokeLater(() -> {
            if (btnStart != null) btnStart.setEnabled(true);
            if (btnStop != null) btnStop.setEnabled(false);
            updateLabel(lblName, "Ime pool-a");
            updateLabel(lblFree, "0");
            updateLabel(lblUsed, "0");
            updateLabel(lblName2, "Ime pool-a 2");
            updateLabel(lblFree2, "0");
            updateLabel(lblUsed2, "0");
        });
    }

    // Thread-safe UI update using EDT
    private void updateLabel(final JLabel label, final String text) {
        if (label == null) {
            return;
        }
        if (SwingUtilities.isEventDispatchThread()) {
            label.setText(text);
        } else {
            SwingUtilities.invokeLater(() -> label.setText(text));
        }
    }

    // Helper to show error messages in the UI
    private void showError(final String message) {
        SwingUtilities.invokeLater(() -> {
            // Could show a JOptionPane or update a status label
            System.err.println("Error: " + message);
            // For now, just print to console; could add a status bar later
        });
    }
}