package router.monitor;

import com.ireasoning.protocol.snmp.*;
import java.awt.EventQueue;
import java.awt.Font;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.JLabel;
import javax.swing.JTextPane;
import java.awt.Label;
import javax.swing.JButton;
import java.awt.event.ActionListener;
import java.io.IOException;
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
import javax.swing.JTree;

public class RouterMonitor {
    private static final Logger LOG = Logger.getLogger(RouterMonitor.class.getName());

    // Refresh interval in seconds
    private int refreshInterval = 5;

    // UI components
    private JFrame frame;
    private JTextField ipField;
    private JTextField intervalField;
    private JLabel lblName;
    private JLabel lblFree;
    private JLabel lblUsed;
    private JLabel lblName2;
    private JLabel lblFree2;
    private JLabel lblUsed2;

    // Chart data
    private XYSeries series5sec = new XYSeries("CPU 5sec");
    private XYSeries series1min = new XYSeries("CPU 1min");
    private XYSeries series5min = new XYSeries("CPU 5min");
    private XYSeriesCollection dataset;
    private JFreeChart chart;
    private ChartPanel chartPanel;

    // SNMP client instance
    private SnmpClient snmpClient;
    private boolean running = true;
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
        frame.setBounds(100, 100, 800, 600);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.getContentPane().setLayout(null);

        // IP field
        ipField = new JTextField();
        ipField.setBounds(180, 50, 150, 25);
        frame.getContentPane().add(ipField);
        ipField.setColumns(10);
        ipField.setText("192.168.1.1"); // default for testing

        // Interval field
        intervalField = new JTextField("5");
        intervalField.setBounds(380, 50, 80, 25);
        frame.getContentPane().add(intervalField);
        intervalField.setColumns(5);

        JLabel lblIp = new JLabel("IP adresa:");
        lblIp.setBounds(100, 52, 80, 18);
        frame.getContentPane().add(lblIp);

        JLabel lblInterval = new JLabel("Interval (s):");
        lblInterval.setBounds(300, 52, 80, 18);
        frame.getContentPane().add(lblInterval);

        // Buttons
        JButton btnStart = new JButton("Pokreni pratjenje");
        btnStart.setBounds(180, 90, 150, 28);
        btnStart.addActionListener(e -> startMonitoring());
        frame.getContentPane().add(btnStart);

        JButton btnStop = new JButton("Zaustavi");
        btnStop.setBounds(380, 90, 100, 28);
        btnStop.addActionListener(e -> stopMonitoring());
        frame.getContentPane().add(btnStop);

        // Labels for CPU/memory - first pool
        lblName = new JLabel("Ime pool-a");
        lblName.setBounds(130, 140, 120, 25);
        frame.getContentPane().add(lblName);

        lblFree = new JLabel("0");
        lblFree.setBounds(260, 140, 80, 25);
        frame.getContentPane().add(lblFree);

        JLabel lblUsedLabel = new JLabel("Zauzeto:");
        lblUsedLabel.setBounds(130, 170, 80, 18);
        frame.getContentPane().add(lblUsedLabel);

        JLabel lblUsedVal = new JLabel("0");
        lblUsedVal.setBounds(260, 170, 80, 25);
        frame.getContentPane().add(lblUsedVal);

        // Labels for second memory pool
        lblName2 = new JLabel("Ime pool-a 2");
        lblName2.setBounds(130, 200, 120, 25);
        frame.getContentPane().add(lblName2);

        lblFree2 = new JLabel("0");
        lblFree2.setBounds(260, 200, 80, 25);
        frame.getContentPane().add(lblFree2);

        JLabel lblUsedLabel2 = new JLabel("Zauzeto memorija:");
        lblUsedLabel2.setBounds(130, 230, 120, 18);
        frame.getContentPane().add(lblUsedLabel2);

        JLabel lblUsedVal2 = new JLabel("0");
        lblUsedVal2.setBounds(260, 230, 80, 25);
        frame.getContentPane().add(lblUsedVal2);

        // Chart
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
        chartPanel.setBounds(20, 260, 760, 320);
        chartPanel.setPreferredSize(new Dimension(760, 320));
        chartPanel.setMouseWheelEnabled(true);
        frame.getContentPane().add(chartPanel);

        frame.setVisible(true);
    }

    private void startMonitoring() {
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

        // Create SNMP client
        try {
            snmpClient = new SnmpClient(ip);
            LOG.info("SNMP client created for IP: " + ip);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Failed to create SNMP client for IP: " + ip, e);
            showError("Cannot connect to SNMP device: " + e.getMessage());
            return;
        }

        // Start monitoring thread
        Thread monitorThread = new Thread(() -> {
            try {
                monitoringLoop();
            } catch (IOException ex) {
                LOG.log(Level.SEVERE, "Monitoring loop error", ex);
                SwingUtilities.invokeLater(() -> {
                    if (lblFree != null) {
                        lblFree.setText("SNMP Error");
                        lblUsed.setText("SNMP Error");
                    }
                    if (lblName2 != null) {
                        lblName2.setText("Error");
                        lblFree2.setText("0");
                        lblUsed2.setText("0");
                    }
                });
            } finally {
                // Client will be closed on stop
            }
        });
        monitorThread.setDaemon(true);
        monitorThread.start();
    }

    private void monitoringLoop() throws IOException {
        int maxPoints = 100; // limit chart points
        int consecutiveErrors = 0;

        while (running) {
            try {
                // Get CPU metrics
                int cpu5sec = snmpClient.getCpu5sec();
                int cpu1min = snmpClient.getCpu1min();
                int cpu5min = snmpClient.getCpu5min();

                // Add to chart series
                series5sec.addOrUpdate(timeCounter, cpu5sec);
                series1min.addOrUpdate(timeCounter, cpu1min);
                series5min.addOrUpdate(timeCounter, cpu5min);

                // Reset error counter on success
                consecutiveErrors = 0;

                // Update UI labels using EDT - dispatch asynchronously
                SwingUtilities.invokeLater(() -> updateLabel(lblFree, String.valueOf(cpu5sec) + "%"));
                SwingUtilities.invokeLater(() -> updateLabel(lblUsed, String.valueOf(cpu1min) + "%"));

                // Get memory metrics for first pool
                String memName = snmpClient.getMemoryName();
                String memUsed = snmpClient.getMemoryUsed();
                String memFree = snmpClient.getMemoryFree();

                SwingUtilities.invokeLater(() -> updateLabel(lblName, memName != null ? memName : "N/A"));
                SwingUtilities.invokeLater(() -> updateLabel(lblFree, memFree != null ? memFree : "0"));
                SwingUtilities.invokeLater(() -> updateLabel(lblUsed, memUsed != null ? memUsed : "0"));

                // Get memory metrics for second pool
                String memName2 = snmpClient.getMemoryName2();
                String memUsed2 = snmpClient.getMemoryUsed2();
                String memFree2 = snmpClient.getMemoryFree2();

                SwingUtilities.invokeLater(() -> updateLabel(lblName2, memName2 != null ? memName2 : "N/A"));
                SwingUtilities.invokeLater(() -> updateLabel(lblFree2, memFree2 != null ? memFree2 : "0"));
                SwingUtilities.invokeLater(() -> updateLabel(lblUsed2, memUsed2 != null ? memUsed2 : "0"));

                timeCounter++;

                // Sleep until next refresh
                Thread.sleep(refreshInterval * 1000);

                // Keep chart limited
                if (timeCounter > maxPoints) {
                    series5sec.remove(0);
                    series1min.remove(0);
                    series5min.remove(0);
                    timeCounter = maxPoints;
                }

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
        if (snmpClient != null) {
            snmpClient.close();
            snmpClient = null;
        }
        // Reset UI on EDT
        SwingUtilities.invokeLater(() -> {
            updateLabel(lblName, "Ime");
            updateLabel(lblFree, "0");
            updateLabel(lblUsed, "0");
            updateLabel(lblName2, "ime pool-a");
            updateLabel(lblFree2, "0");
            updateLabel(lblUsed2, "0");
        });
        timeCounter = 0;
    }

    // Thread-safe UI update using EDT
    private void updateLabel(final JLabel label, final String text) {
        if (label == null || label.isShowing() == false) {
            return;
        }
        // Use SwingUtilities to ensure we're on the EDT
        SwingUtilities.invokeLater(() -> {
            if (label != null) {
                label.setText(text);
            }
        });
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