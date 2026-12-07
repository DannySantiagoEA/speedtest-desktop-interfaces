package com.speedtest.view;

import com.speedtest.model.MuestraTelemetria;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.geom.Ellipse2D;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.AxisLocation;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.block.BlockBorder;
import org.jfree.chart.labels.StandardXYToolTipGenerator;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.title.LegendTitle;
import org.jfree.chart.ui.Layer;
import org.jfree.chart.ui.RectangleAnchor;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.chart.ui.TextAnchor;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

/**
 * Tarea #27 (HU-06 / RF-VIS-02): Panel de graficación temporal bidimensional
 * sincronizada con doble eje Y utilizando JFreeChart 1.5.4 (XYPlot dual): - Eje
 * X común : Tiempo transcurrido (s). - Eje Y primario (I) : Throughput de
 * Descarga y Subida (Mbps). - Eje Y secundario(D): Latencia Ping / RTT (ms) +
 * línea de media y pérdidas.
 *
 * Soporta actualización en vivo cada Δt = 200 ms en el EDT y carga
 * retrospectiva completa de sesiones históricas (preparado para HU-08).
 */
public class PanelGraficaTemporalDual extends JPanel {

    // Paleta oscura de analizador de red (unificada con los instrumentos de la HU-05)
    private static final Color COLOR_FONDO_EXTERIOR = new Color(15, 23, 42);
    private static final Color COLOR_FONDO_PLOT = new Color(19, 28, 49);
    private static final Color COLOR_BORDE_TARJETA = new Color(30, 41, 59);
    private static final Color COLOR_GRILLA = new Color(45, 58, 84);
    private static final Color COLOR_TEXTO_CLARO = new Color(241, 245, 249);
    private static final Color COLOR_TEXTO_SEC = new Color(148, 163, 184);

    // Colores de alta diferenciación para series y ejes
    private static final Color COLOR_DESCARGA = new Color(56, 189, 248);   // Azul cielo
    private static final Color COLOR_SUBIDA = new Color(167, 139, 250);    // Violeta luminoso
    private static final Color COLOR_LATENCIA = new Color(251, 191, 36);   // Ámbar brillante
    private static final Color COLOR_PERDIDA = new Color(248, 113, 113);   // Rojo coral
    private static final Color COLOR_MARCA_FASE = new Color(100, 116, 139);

    private static final Color COLOR_BTN_ZOOM = new Color(37, 99, 235);
    private static final double PASO_TRANSICION_FASE_SEG = 0.20;

    // Datasets y series JFreeChart (Dataset 0 = Throughput Mbps | Dataset 1 = Latencia RTT ms)
    private final XYSeries serieDescarga;
    private final XYSeries serieSubida;
    private final XYSeries serieLatenciaRtt;
    private final XYSeriesCollection datasetThroughput;
    private final XYSeriesCollection datasetLatencia;

    private final JFreeChart chart;
    private final XYPlot plot;
    private final ChartPanel chartPanel;
    private XYLineAndShapeRenderer rendererThroughput;
    private XYLineAndShapeRenderer rendererLatencia;

    // Controles interactivos de la barra superior del gráfico
    private JCheckBox chkMostrarDescarga;
    private JCheckBox chkMostrarSubida;
    private JCheckBox chkMostrarLatencia;
    private JCheckBox chkSuperponerFases;
    private JButton btnRestablecerZoom;
    private JLabel lblResumenGrafica;

    // Estado cronológico y memoria interna para conmutar modos sin perder puntos
    private final List<PuntoTelemetria> historialPuntos = new ArrayList<>();
    private final List<Double> tiemposPerdidaContinua = new ArrayList<>();
    private final List<Double> tiemposPerdidaSuperpuesta = new ArrayList<>();

    private double offsetFaseActual = 0.0;
    private double tiempoGlobalMaximo = 0.0;
    private double inicioFaseDownSeg = -1.0;
    private double inicioFaseUpSeg = -1.0;
    private double rttPromedioReferencia = 0.0;
    private double picoDescargaMbps = 0.0;
    private double picoSubidaMbps = 0.0;
    private int totalPerdidos = 0;

    public PanelGraficaTemporalDual() {
        // autoSort = false, allowDuplicateXValues = true para estabilidad en streaming 5 Hz
        this.serieDescarga = new XYSeries("Descarga (Mbps)", false, true);
        this.serieSubida = new XYSeries("Subida (Mbps)", false, true);
        this.serieLatenciaRtt = new XYSeries("Latencia RTT (ms)", false, true);

        this.datasetThroughput = new XYSeriesCollection();
        this.datasetThroughput.addSeries(serieDescarga);
        this.datasetThroughput.addSeries(serieSubida);

        this.datasetLatencia = new XYSeriesCollection();
        this.datasetLatencia.addSeries(serieLatenciaRtt);

        this.chart = ChartFactory.createXYLineChart(
                "Curvas Temporales Sincronizadas: Throughput (Mbps) vs. Latencia RTT (ms)",
                "Tiempo Transcurrido (s)",
                "Throughput (Mbps)",
                datasetThroughput,
                PlotOrientation.VERTICAL,
                true,
                true,
                false
        );
        this.plot = chart.getXYPlot();
        configurarEstiloYDobleEje();

        this.chartPanel = new ChartPanel(chart, true);
        this.chartPanel.setMouseWheelEnabled(true);
        this.chartPanel.setDomainZoomable(true);
        this.chartPanel.setRangeZoomable(true);
        this.chartPanel.setBackground(COLOR_FONDO_EXTERIOR);
        this.chartPanel.setPreferredSize(new Dimension(800, 340));

        inicializarLayoutYControles();
    }

    // =========================================================================
    // CONFIGURACIÓN DEL XYPLOT DUAL (EJE X COMÚN + Y1 MBPS + Y2 RTT MS)
    // =========================================================================
    private void configurarEstiloYDobleEje() {
        chart.setBackgroundPaint(COLOR_FONDO_EXTERIOR);
        chart.setAntiAlias(true);
        chart.setTextAntiAlias(true);
        chart.setPadding(new RectangleInsets(6, 8, 6, 8));

        if (chart.getTitle() != null) {
            chart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 14));
            chart.getTitle().setPaint(COLOR_TEXTO_CLARO);
        }

        LegendTitle leyenda = chart.getLegend();
        if (leyenda != null) {
            leyenda.setBackgroundPaint(COLOR_FONDO_EXTERIOR);
            leyenda.setItemPaint(COLOR_TEXTO_CLARO);
            leyenda.setItemFont(new Font("Segoe UI", Font.BOLD, 11));
            leyenda.setFrame(BlockBorder.NONE);
            leyenda.setPosition(RectangleEdge.TOP);
        }

        // Lienzo principal del XYPlot
        plot.setBackgroundPaint(COLOR_FONDO_PLOT);
        plot.setDomainGridlinePaint(COLOR_GRILLA);
        plot.setRangeGridlinePaint(COLOR_GRILLA);
        plot.setOutlinePaint(COLOR_BORDE_TARJETA);
        plot.setDomainCrosshairVisible(true);
        plot.setRangeCrosshairVisible(true);
        plot.setDomainCrosshairPaint(new Color(148, 163, 184, 130));
        plot.setRangeCrosshairPaint(new Color(148, 163, 184, 130));

        // 1. Eje X común: Tiempo transcurrido (s)
        NumberAxis ejeTiempo = (NumberAxis) plot.getDomainAxis();
        ejeTiempo.setLabel("Tiempo Transcurrido (s)");
        ejeTiempo.setLabelFont(new Font("Segoe UI", Font.BOLD, 12));
        ejeTiempo.setLabelPaint(COLOR_TEXTO_CLARO);
        ejeTiempo.setTickLabelFont(new Font("Consolas", Font.PLAIN, 11));
        ejeTiempo.setTickLabelPaint(COLOR_TEXTO_SEC);
        ejeTiempo.setAxisLinePaint(COLOR_GRILLA);
        ejeTiempo.setTickMarkPaint(COLOR_GRILLA);
        ejeTiempo.setAutoRange(true);
        ejeTiempo.setAutoRangeIncludesZero(true);
        ejeTiempo.setAutoRangeMinimumSize(2.0);
        ejeTiempo.setLowerMargin(0.02);
        ejeTiempo.setUpperMargin(0.04);

        // 2. Eje Y primario (Izquierdo): Throughput en Mbps
        NumberAxis ejeVelocidad = (NumberAxis) plot.getRangeAxis(0);
        ejeVelocidad.setLabel("Velocidad / Throughput (Mbps)");
        ejeVelocidad.setLabelFont(new Font("Segoe UI", Font.BOLD, 12));
        ejeVelocidad.setLabelPaint(COLOR_DESCARGA);
        ejeVelocidad.setTickLabelFont(new Font("Consolas", Font.PLAIN, 11));
        ejeVelocidad.setTickLabelPaint(COLOR_DESCARGA);
        ejeVelocidad.setAxisLinePaint(COLOR_DESCARGA);
        ejeVelocidad.setTickMarkPaint(COLOR_DESCARGA);
        ejeVelocidad.setAutoRange(true);
        ejeVelocidad.setAutoRangeIncludesZero(true);
        ejeVelocidad.setAutoRangeMinimumSize(10.0);
        ejeVelocidad.setUpperMargin(0.15);
        plot.setRangeAxisLocation(0, AxisLocation.BOTTOM_OR_LEFT);

        // 3. Eje Y secundario (Derecho): Latencia RTT en ms
        NumberAxis ejeLatencia = new NumberAxis("Latencia Ping / RTT (ms)");
        ejeLatencia.setLabelFont(new Font("Segoe UI", Font.BOLD, 12));
        ejeLatencia.setLabelPaint(COLOR_LATENCIA);
        ejeLatencia.setTickLabelFont(new Font("Consolas", Font.PLAIN, 11));
        ejeLatencia.setTickLabelPaint(COLOR_LATENCIA);
        ejeLatencia.setAxisLinePaint(COLOR_LATENCIA);
        ejeLatencia.setTickMarkPaint(COLOR_LATENCIA);
        ejeLatencia.setAutoRange(true);
        ejeLatencia.setAutoRangeIncludesZero(true);
        ejeLatencia.setAutoRangeMinimumSize(10.0);
        ejeLatencia.setUpperMargin(0.22);

        plot.setRangeAxis(1, ejeLatencia);
        plot.setRangeAxisLocation(1, AxisLocation.BOTTOM_OR_RIGHT);
        plot.setDataset(1, datasetLatencia);
        plot.mapDatasetToRangeAxis(0, 0);
        plot.mapDatasetToRangeAxis(1, 1);

        // 4. Renderizador primario (Dataset 0: Descarga y Subida en Mbps)
        rendererThroughput = new XYLineAndShapeRenderer(true, true);
        rendererThroughput.setSeriesPaint(0, COLOR_DESCARGA);
        rendererThroughput.setSeriesStroke(0, new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        rendererThroughput.setSeriesShape(0, new Ellipse2D.Double(-2.5, -2.5, 5.0, 5.0));
        rendererThroughput.setSeriesShapesVisible(0, true);

        rendererThroughput.setSeriesPaint(1, COLOR_SUBIDA);
        rendererThroughput.setSeriesStroke(1, new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        rendererThroughput.setSeriesShape(1, new Ellipse2D.Double(-2.5, -2.5, 5.0, 5.0));
        rendererThroughput.setSeriesShapesVisible(1, true);

        rendererThroughput.setDefaultToolTipGenerator(new StandardXYToolTipGenerator(
                "{0} | t = {1} s -> {2} Mbps",
                new DecimalFormat("0.00"),
                new DecimalFormat("0.00")));
        plot.setRenderer(0, rendererThroughput);

        // 5. Renderizador secundario (Dataset 1: Latencia RTT en ms)
        rendererLatencia = new XYLineAndShapeRenderer(true, true);
        rendererLatencia.setSeriesPaint(0, COLOR_LATENCIA);
        rendererLatencia.setSeriesStroke(0, new BasicStroke(
                2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        rendererLatencia.setSeriesShape(0, new Ellipse2D.Double(-3.0, -3.0, 6.0, 6.0));
        rendererLatencia.setSeriesShapesVisible(0, true);
        rendererLatencia.setDefaultToolTipGenerator(new StandardXYToolTipGenerator(
                "{0} | t = {1} s -> {2} ms",
                new DecimalFormat("0.00"),
                new DecimalFormat("0.00")));
        plot.setRenderer(1, rendererLatencia);
    }

    private void inicializarLayoutYControles() {
        setLayout(new BorderLayout(0, 0));
        setBackground(COLOR_FONDO_EXTERIOR);
        setDoubleBuffered(true);
        setBorder(new LineBorder(COLOR_BORDE_TARJETA, 1, true));

        // Barra superior de controles de serie, modo de eje X y zoom
        JPanel barraControles = new JPanel(new BorderLayout(8, 0));
        barraControles.setBackground(new Color(20, 30, 52));
        barraControles.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COLOR_BORDE_TARJETA),
                new EmptyBorder(5, 10, 5, 10)
        ));

        JPanel panelChecks = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        panelChecks.setOpaque(false);

        chkMostrarDescarga = crearCheckSerie("Descarga (Mbps)", COLOR_DESCARGA, true);
        chkMostrarSubida = crearCheckSerie("Subida (Mbps)", COLOR_SUBIDA, true);
        chkMostrarLatencia = crearCheckSerie("Latencia RTT (ms)", COLOR_LATENCIA, true);
        chkSuperponerFases = crearCheckSerie("Superponer fases (t = 0 s)", COLOR_TEXTO_CLARO, false);

        chkMostrarDescarga.addActionListener(e
                -> rendererThroughput.setSeriesVisible(0, chkMostrarDescarga.isSelected()));
        chkMostrarSubida.addActionListener(e
                -> rendererThroughput.setSeriesVisible(1, chkMostrarSubida.isSelected()));
        chkMostrarLatencia.addActionListener(e
                -> rendererLatencia.setSeriesVisible(0, chkMostrarLatencia.isSelected()));
        chkSuperponerFases.addActionListener(e -> reconstruirGraficaDesdeHistorial());

        btnRestablecerZoom = new JButton("Restablecer Zoom");
        btnRestablecerZoom.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnRestablecerZoom.setBackground(COLOR_BTN_ZOOM);
        btnRestablecerZoom.setForeground(Color.WHITE);
        btnRestablecerZoom.setFocusPainted(false);
        btnRestablecerZoom.setContentAreaFilled(false);
        btnRestablecerZoom.setOpaque(true);
        btnRestablecerZoom.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnRestablecerZoom.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BTN_ZOOM.darker(), 1, true),
                new EmptyBorder(3, 10, 3, 10)
        ));
        btnRestablecerZoom.addActionListener(e -> chartPanel.restoreAutoBounds());

        panelChecks.add(chkMostrarDescarga);
        panelChecks.add(chkMostrarSubida);
        panelChecks.add(chkMostrarLatencia);
        panelChecks.add(chkSuperponerFases);
        panelChecks.add(btnRestablecerZoom);

        lblResumenGrafica = new JLabel("Muestras: 0 | Pico Down: 0.00 Mbps | Pico Up: 0.00 Mbps | RTT Prom: 0.00 ms");
        lblResumenGrafica.setFont(new Font("Consolas", Font.BOLD, 11));
        lblResumenGrafica.setForeground(COLOR_TEXTO_SEC);

        barraControles.add(panelChecks, BorderLayout.WEST);
        barraControles.add(lblResumenGrafica, BorderLayout.EAST);

        add(barraControles, BorderLayout.NORTH);
        add(chartPanel, BorderLayout.CENTER);
    }

    private JCheckBox crearCheckSerie(String texto, Color colorTexto, boolean seleccionado) {
        JCheckBox chk = new JCheckBox(texto, seleccionado);
        chk.setOpaque(false);
        chk.setFocusPainted(false);
        chk.setForeground(colorTexto);
        chk.setFont(new Font("Segoe UI", Font.BOLD, 11));
        chk.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return chk;
    }

    // =========================================================================
    // API PÚBLICA MVC PARA STREAMING A 200 MS Y CARGA RETROSPECTIVA
    // =========================================================================
    /**
     * Limpia todas las series, marcadores de fase y contadores para un nuevo
     * ensayo.
     */
    public void prepararNuevoEnsayo(String destinoEtiqueta) {
        ejecutarEnEDT(() -> {
            historialPuntos.clear();
            tiemposPerdidaContinua.clear();
            tiemposPerdidaSuperpuesta.clear();
            offsetFaseActual = 0.0;
            tiempoGlobalMaximo = 0.0;
            inicioFaseDownSeg = -1.0;
            inicioFaseUpSeg = -1.0;
            rttPromedioReferencia = 0.0;
            picoDescargaMbps = 0.0;
            picoSubidaMbps = 0.0;
            totalPerdidos = 0;

            serieDescarga.clear();
            serieSubida.clear();
            serieLatenciaRtt.clear();
            plot.clearDomainMarkers();
            plot.clearRangeMarkers(1);

            String sufijo = (destinoEtiqueta != null && !destinoEtiqueta.isEmpty())
                    ? " [" + destinoEtiqueta + "]"
                    : "";
            chart.setTitle("Curvas Temporales Sincronizadas: Throughput vs. Latencia RTT" + sufijo);
            actualizarEtiquetaResumen();
        });
    }

    /**
     * Registra una muestra en vivo de la Fase 1 (PING / RTT).
     */
    public void registrarMuestraPing(double tiempoFaseSeg, double rttMs,
            boolean paquetePerdido, double rttPromedioActual) {
        ejecutarEnEDT(() -> {
            double tFase = Math.max(0.0, tiempoFaseSeg);
            double tCont = tFase;
            tiempoGlobalMaximo = Math.max(tiempoGlobalMaximo, tCont);
            rttPromedioReferencia = Math.max(0.0, rttPromedioActual);

            historialPuntos.add(new PuntoTelemetria("PING", tFase, tCont, 0.0, rttMs, paquetePerdido));

            double tGraf = chkSuperponerFases.isSelected() ? tFase : tCont;
            if (paquetePerdido) {
                totalPerdidos++;
                tiemposPerdidaContinua.add(tCont);
                tiemposPerdidaSuperpuesta.add(tFase);
                serieLatenciaRtt.add(tGraf, null);
                agregarMarcadorPerdida(tGraf);
            } else {
                serieLatenciaRtt.add(tGraf, Math.max(0.0, rttMs));
            }

            actualizarMarcadorRttPromedio();
            actualizarEtiquetaResumen();
        });
    }

    /**
     * Registra la transición desde Fase PING hacia Fase DOWNLOAD en el eje
     * temporal común.
     */
    public void marcarInicioFaseDescarga() {
        ejecutarEnEDT(() -> {
            offsetFaseActual = (tiempoGlobalMaximo > 0.0)
                    ? tiempoGlobalMaximo + PASO_TRANSICION_FASE_SEG
                    : 0.0;
            inicioFaseDownSeg = offsetFaseActual;
            if (!chkSuperponerFases.isSelected() && inicioFaseDownSeg > 0.0) {
                agregarMarcadorFase(inicioFaseDownSeg, "FASE DOWN", COLOR_DESCARGA);
            }
        });
    }

    /**
     * Registra una muestra en vivo de la Fase 2 (DOWNLOAD cada Δt = 200 ms).
     */
    public void registrarMuestraDescarga(double tiempoFaseSeg, double velocidadMbps) {
        ejecutarEnEDT(() -> {
            double tFase = Math.max(0.0, tiempoFaseSeg);
            double tCont = offsetFaseActual + tFase;
            double vel = Math.max(0.0, velocidadMbps);

            tiempoGlobalMaximo = Math.max(tiempoGlobalMaximo, tCont);
            picoDescargaMbps = Math.max(picoDescargaMbps, vel);

            historialPuntos.add(new PuntoTelemetria("DOWN", tFase, tCont, vel, 0.0, false));

            double tGraf = chkSuperponerFases.isSelected() ? tFase : tCont;
            serieDescarga.add(tGraf, vel);
            actualizarEtiquetaResumen();
        });
    }

    /**
     * Registra la transición desde Fase DOWNLOAD hacia Fase UPLOAD en el eje
     * temporal común.
     */
    public void marcarInicioFaseSubida() {
        ejecutarEnEDT(() -> {
            offsetFaseActual = (tiempoGlobalMaximo > 0.0)
                    ? tiempoGlobalMaximo + PASO_TRANSICION_FASE_SEG
                    : 0.0;
            inicioFaseUpSeg = offsetFaseActual;
            if (!chkSuperponerFases.isSelected() && inicioFaseUpSeg > 0.0) {
                agregarMarcadorFase(inicioFaseUpSeg, "FASE UP", COLOR_SUBIDA);
            }
        });
    }

    /**
     * Registra una muestra en vivo de la Fase 3 (UPLOAD cada Δt = 200 ms).
     */
    public void registrarMuestraSubida(double tiempoFaseSeg, double velocidadMbps) {
        ejecutarEnEDT(() -> {
            double tFase = Math.max(0.0, tiempoFaseSeg);
            double tCont = offsetFaseActual + tFase;
            double vel = Math.max(0.0, velocidadMbps);

            tiempoGlobalMaximo = Math.max(tiempoGlobalMaximo, tCont);
            picoSubidaMbps = Math.max(picoSubidaMbps, vel);

            historialPuntos.add(new PuntoTelemetria("UP", tFase, tCont, vel, 0.0, false));

            double tGraf = chkSuperponerFases.isSelected() ? tFase : tCont;
            serieSubida.add(tGraf, vel);
            actualizarEtiquetaResumen();
        });
    }

    /**
     * Reconstruye la gráfica dual completa a partir de una lista consolidada de
     * MuestraTelemetria (útil para ensayos guardados en MySQL / HU-08).
     */
    public void cargarSerieHistorica(String tituloDestino, List<MuestraTelemetria> muestras, double rttPromedio) {
        ejecutarEnEDT(() -> {
            prepararNuevoEnsayo(tituloDestino);
            if (muestras == null || muestras.isEmpty()) {
                return;
            }
            this.rttPromedioReferencia = Math.max(0.0, rttPromedio);

            String etapaAnterior = "";
            for (MuestraTelemetria m : muestras) {
                String etapa = (m.getEtapa() != null) ? m.getEtapa().trim().toUpperCase(Locale.ROOT) : "PING";
                if (!etapa.equals(etapaAnterior)) {
                    if ("DOWN".equals(etapa)) {
                        offsetFaseActual = (tiempoGlobalMaximo > 0.0)
                                ? tiempoGlobalMaximo + PASO_TRANSICION_FASE_SEG : 0.0;
                        inicioFaseDownSeg = offsetFaseActual;
                    } else if ("UP".equals(etapa)) {
                        offsetFaseActual = (tiempoGlobalMaximo > 0.0)
                                ? tiempoGlobalMaximo + PASO_TRANSICION_FASE_SEG : 0.0;
                        inicioFaseUpSeg = offsetFaseActual;
                    }
                    etapaAnterior = etapa;
                }

                double tFase = Math.max(0.0, m.getTiempoTranscurridoSeg());
                double tCont = ("PING".equals(etapa) ? tFase : offsetFaseActual + tFase);
                tiempoGlobalMaximo = Math.max(tiempoGlobalMaximo, tCont);

                if ("PING".equals(etapa)) {
                    if (m.isPaquetePerdido()) {
                        totalPerdidos++;
                        tiemposPerdidaContinua.add(tCont);
                        tiemposPerdidaSuperpuesta.add(tFase);
                    }
                    historialPuntos.add(new PuntoTelemetria("PING", tFase, tCont, 0.0,
                            m.getLatenciaInstMs(), m.isPaquetePerdido()));
                } else if ("DOWN".equals(etapa)) {
                    double vel = Math.max(0.0, m.getVelocidadInstMbps());
                    picoDescargaMbps = Math.max(picoDescargaMbps, vel);
                    historialPuntos.add(new PuntoTelemetria("DOWN", tFase, tCont, vel, 0.0, false));
                } else if ("UP".equals(etapa)) {
                    double vel = Math.max(0.0, m.getVelocidadInstMbps());
                    picoSubidaMbps = Math.max(picoSubidaMbps, vel);
                    historialPuntos.add(new PuntoTelemetria("UP", tFase, tCont, vel, 0.0, false));
                }
            }

            reconstruirGraficaDesdeHistorial();
        });
    }

    public int getTotalPuntosRegistrados() {
        return historialPuntos.size();
    }

    public XYPlot getXYPlot() {
        return plot;
    }

    public ChartPanel getChartPanel() {
        return chartPanel;
    }

    // =========================================================================
    // RECONSTRUCCIÓN SIN PARPADEO Y MARCADORES AUXILIARES
    // =========================================================================
    private void reconstruirGraficaDesdeHistorial() {
        boolean superpuesto = chkSuperponerFases.isSelected();

        serieDescarga.setNotify(false);
        serieSubida.setNotify(false);
        serieLatenciaRtt.setNotify(false);
        try {
            serieDescarga.clear();
            serieSubida.clear();
            serieLatenciaRtt.clear();
            plot.clearDomainMarkers();

            if (!superpuesto) {
                if (inicioFaseDownSeg > 0.0) {
                    agregarMarcadorFase(inicioFaseDownSeg, "FASE DOWN", COLOR_DESCARGA);
                }
                if (inicioFaseUpSeg > 0.0) {
                    agregarMarcadorFase(inicioFaseUpSeg, "FASE UP", COLOR_SUBIDA);
                }
            }

            for (PuntoTelemetria p : historialPuntos) {
                double t = superpuesto ? p.tiempoFaseSeg : p.tiempoContinuoSeg;
                if ("PING".equals(p.etapa)) {
                    if (p.paquetePerdido) {
                        serieLatenciaRtt.add(t, null, false);
                    } else {
                        serieLatenciaRtt.add(t, Math.max(0.0, p.latenciaMs), false);
                    }
                } else if ("DOWN".equals(p.etapa)) {
                    serieDescarga.add(t, p.velocidadMbps, false);
                } else if ("UP".equals(p.etapa)) {
                    serieSubida.add(t, p.velocidadMbps, false);
                }
            }

            List<Double> marcasPerdida = superpuesto ? tiemposPerdidaSuperpuesta : tiemposPerdidaContinua;
            for (Double tLoss : marcasPerdida) {
                agregarMarcadorPerdida(tLoss);
            }

            actualizarMarcadorRttPromedio();
            chartPanel.restoreAutoBounds();
            actualizarEtiquetaResumen();
        } finally {
            serieDescarga.setNotify(true);
            serieSubida.setNotify(true);
            serieLatenciaRtt.setNotify(true);
        }
    }

    private void agregarMarcadorFase(double tiempoSeg, String etiqueta, Color colorEtiqueta) {
        ValueMarker marker = new ValueMarker(tiempoSeg);
        marker.setPaint(COLOR_MARCA_FASE);
        marker.setStroke(new BasicStroke(
                1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, new float[]{5.0f, 5.0f}, 0.0f));
        marker.setLabel(etiqueta);
        marker.setLabelFont(new Font("Segoe UI", Font.BOLD, 10));
        marker.setLabelPaint(colorEtiqueta);
        marker.setLabelAnchor(RectangleAnchor.TOP_LEFT);
        marker.setLabelTextAnchor(TextAnchor.TOP_LEFT);
        marker.setLabelOffset(new RectangleInsets(4, 5, 0, 0));
        plot.addDomainMarker(marker, Layer.FOREGROUND);
    }

    private void agregarMarcadorPerdida(double tiempoSeg) {
        ValueMarker marker = new ValueMarker(tiempoSeg);
        marker.setPaint(new Color(COLOR_PERDIDA.getRed(), COLOR_PERDIDA.getGreen(), COLOR_PERDIDA.getBlue(), 190));
        marker.setStroke(new BasicStroke(
                1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, new float[]{3.0f, 3.0f}, 0.0f));
        marker.setLabel("Loss");
        marker.setLabelFont(new Font("Segoe UI", Font.BOLD, 9));
        marker.setLabelPaint(COLOR_PERDIDA);
        marker.setLabelAnchor(RectangleAnchor.BOTTOM_LEFT);
        marker.setLabelTextAnchor(TextAnchor.BOTTOM_LEFT);
        plot.addDomainMarker(marker, Layer.FOREGROUND);
    }

    private void actualizarMarcadorRttPromedio() {
        plot.clearRangeMarkers(1);
        if (rttPromedioReferencia <= 0.0) {
            return;
        }
        ValueMarker marcadorProm = new ValueMarker(rttPromedioReferencia);
        marcadorProm.setPaint(new Color(COLOR_LATENCIA.getRed(), COLOR_LATENCIA.getGreen(), COLOR_LATENCIA.getBlue(), 140));
        marcadorProm.setStroke(new BasicStroke(
                1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, new float[]{6.0f, 4.0f}, 0.0f));
        marcadorProm.setLabel(String.format(Locale.US, "RTT Prom: %.2f ms", rttPromedioReferencia));
        marcadorProm.setLabelFont(new Font("Consolas", Font.BOLD, 10));
        marcadorProm.setLabelPaint(COLOR_LATENCIA);
        marcadorProm.setLabelAnchor(RectangleAnchor.TOP_RIGHT);
        marcadorProm.setLabelTextAnchor(TextAnchor.BOTTOM_RIGHT);
        plot.addRangeMarker(1, marcadorProm, Layer.FOREGROUND);
    }

    private void actualizarEtiquetaResumen() {
        lblResumenGrafica.setText(String.format(Locale.US,
                "Muestras: %d | Pico Down: %.2f Mbps | Pico Up: %.2f Mbps | RTT Prom: %.2f ms | Perd: %d",
                historialPuntos.size(), picoDescargaMbps, picoSubidaMbps, rttPromedioReferencia, totalPerdidos));
    }

    private void ejecutarEnEDT(Runnable accion) {
        if (SwingUtilities.isEventDispatchThread()) {
            accion.run();
        } else {
            SwingUtilities.invokeLater(accion);
        }
    }

    private static class PuntoTelemetria {

        final String etapa;
        final double tiempoFaseSeg;
        final double tiempoContinuoSeg;
        final double velocidadMbps;
        final double latenciaMs;
        final boolean paquetePerdido;

        PuntoTelemetria(String etapa, double tiempoFaseSeg, double tiempoContinuoSeg,
                double velocidadMbps, double latenciaMs, boolean paquetePerdido) {
            this.etapa = etapa;
            this.tiempoFaseSeg = tiempoFaseSeg;
            this.tiempoContinuoSeg = tiempoContinuoSeg;
            this.velocidadMbps = velocidadMbps;
            this.latenciaMs = latenciaMs;
            this.paquetePerdido = paquetePerdido;
        }
    }

    // =========================================================================
    // PRUEBA VISUAL AISLADA DE TAREA #27 (Shift + F6 en NetBeans)
    // =========================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame marco = new JFrame("QA Visual Tarea #27 (HU-06) - Curvas 2D Sincronizadas con Doble Eje");
            marco.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            marco.setLayout(new BorderLayout(8, 8));
            marco.getContentPane().setBackground(new Color(241, 245, 249));

            PanelGraficaTemporalDual grafica = new PanelGraficaTemporalDual();
            marco.add(grafica, BorderLayout.CENTER);

            JButton btnSimular = new JButton("► Simular Streaming 200 ms (PING + DOWN + UP)");
            btnSimular.setContentAreaFilled(false);
            btnSimular.setOpaque(true);
            btnSimular.setBackground(new Color(25, 135, 84));
            btnSimular.setForeground(Color.WHITE);
            btnSimular.setFocusPainted(false);
            btnSimular.setFont(new Font("Segoe UI", Font.BOLD, 12));

            JButton btnLimpiar = new JButton("■ Limpiar");
            btnLimpiar.setContentAreaFilled(false);
            btnLimpiar.setOpaque(true);
            btnLimpiar.setBackground(new Color(71, 85, 105));
            btnLimpiar.setForeground(Color.WHITE);
            btnLimpiar.setFocusPainted(false);
            btnLimpiar.setFont(new Font("Segoe UI", Font.BOLD, 12));

            final Timer[] simTimer = new Timer[1];
            btnSimular.addActionListener(e -> {
                if (simTimer[0] != null && simTimer[0].isRunning()) {
                    simTimer[0].stop();
                }
                grafica.prepararNuevoEnsayo("speed.cloudflare.com:443 [QA-27]");
                final int[] tick = {0};
                final double[] sumaRtt = {0.0};
                final int[] rec = {0};

                simTimer[0] = new Timer(200, ev -> {
                    int k = ++tick[0];
                    if (k <= 15) {
                        boolean perdido = (k == 8); // Simula 1 paquete perdido en medio del sondeo
                        double rtt = perdido ? 0.0 : (31.0 + 9.0 * Math.sin(k * 0.7) + (k % 3) * 2.5);
                        if (!perdido) {
                            sumaRtt[0] += rtt;
                            rec[0]++;
                        }
                        double prom = (rec[0] > 0) ? (sumaRtt[0] / rec[0]) : 0.0;
                        grafica.registrarMuestraPing((k - 1) * 0.2, rtt, perdido, prom);
                    } else if (k <= 40) {
                        int idx = k - 15;
                        if (idx == 1) {
                            grafica.marcarInicioFaseDescarga();
                        }
                        double down = Math.min(142.0, 22.0 + idx * 5.2 + 12.0 * Math.sin(idx * 0.55));
                        grafica.registrarMuestraDescarga(idx * 0.2, down);
                    } else if (k <= 65) {
                        int idx = k - 40;
                        if (idx == 1) {
                            grafica.marcarInicioFaseSubida();
                        }
                        double up = 18.0 + idx * 1.4 + 6.5 * Math.cos(idx * 0.6);
                        grafica.registrarMuestraSubida(idx * 0.2, up);
                    } else {
                        ((Timer) ev.getSource()).stop();
                    }
                });
                simTimer[0].start();
            });

            btnLimpiar.addActionListener(e -> {
                if (simTimer[0] != null && simTimer[0].isRunning()) {
                    simTimer[0].stop();
                }
                grafica.prepararNuevoEnsayo("En espera");
            });

            JPanel barraSur = new JPanel();
            barraSur.setOpaque(false);
            barraSur.add(btnSimular);
            barraSur.add(btnLimpiar);
            marco.add(barraSur, BorderLayout.SOUTH);

            marco.setSize(1060, 560);
            marco.setLocationRelativeTo(null);
            marco.setVisible(true);
        });
    }
}
