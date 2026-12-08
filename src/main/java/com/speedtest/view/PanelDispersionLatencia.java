package com.speedtest.view;

import com.speedtest.model.MuestraTelemetria;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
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
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.block.BlockBorder;
import org.jfree.chart.labels.StandardXYToolTipGenerator;
import org.jfree.chart.plot.IntervalMarker;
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
 * Tarea #28 (HU-06 / RF-VIS-03): Visor de dispersión (Scatter Plot) de muestras
 * individuales de latencia (RTT_i) frente a la línea base de latencia media,
 * evidenciando picos transitorios de jitter/bufferbloat, banda de variabilidad
 * (±Jitter) y marcas discretas de paquetes sin respuesta (Loss / Timeout).
 */
public class PanelDispersionLatencia extends JPanel {

    // Umbrales diagnósticos para detección visual de picos transitorios
    private static final double UMBRAL_DESVIACION_MIN_MS = 15.0;
    private static final double UMBRAL_SALTO_JITTER_MS = 25.0;
    private static final double UMBRAL_SLA_LATENCIA_MS = 150.0;

    // Paleta de analizador técnico (unificada con HU-05 y Tarea #27)
    private static final Color COLOR_FONDO_EXTERIOR = new Color(15, 23, 42);
    private static final Color COLOR_FONDO_PLOT = new Color(19, 28, 49);
    private static final Color COLOR_BORDE_TARJETA = new Color(30, 41, 59);
    private static final Color COLOR_GRILLA = new Color(45, 58, 84);
    private static final Color COLOR_TEXTO_CLARO = new Color(241, 245, 249);
    private static final Color COLOR_TEXTO_SEC = new Color(148, 163, 184);

    // Colores semánticos del Scatter Plot
    private static final Color COLOR_MUESTRA_NORMAL = new Color(52, 211, 153);     // Verde esmeralda
    private static final Color COLOR_PICO_JITTER = new Color(251, 191, 36);        // Ámbar brillante
    private static final Color COLOR_PAQUETE_PERDIDO = new Color(248, 113, 113);   // Rojo coral
    private static final Color COLOR_LINEA_MEDIA = new Color(56, 189, 248);        // Azul cielo
    private static final Color COLOR_BANDA_JITTER = new Color(56, 189, 248, 38);   // Envolvente translúcida
    private static final Color COLOR_LINEA_SLA = new Color(239, 68, 68, 175);
    private static final Color COLOR_BTN_ZOOM = new Color(37, 99, 235);

    // Series discretas del Scatter Plot (sin líneas de unión)
    private final XYSeries serieNormales;
    private final XYSeries seriePicosJitter;
    private final XYSeries seriePerdidos;
    private final XYSeriesCollection datasetDispersion;

    private final JFreeChart chart;
    private final XYPlot plot;
    private final ChartPanel chartPanel;
    private XYLineAndShapeRenderer rendererDispersion;

    // Controles interactivos
    private JCheckBox chkMostrarBandaJitter;
    private JCheckBox chkMostrarUmbralSla;
    private JCheckBox chkEjePorSecuencia;
    private JButton btnRestablecerZoom;
    private JLabel lblResumenEstadistico;

    // Memoria de muestras de sondeo para reclasificación exacta contra la media vigente
    private final List<RegistroLatencia> registros = new ArrayList<>();
    private double rttMediaActual = 0.0;
    private double jitterAcumuladoActual = 0.0;
    private double desviacionEstandarActual = 0.0;
    private int conteoPicosActual = 0;
    private int conteoPerdidosActual = 0;

    public PanelDispersionLatencia() {
        this.serieNormales = new XYSeries("Latencia Estable (ms)", false, true);
        this.seriePicosJitter = new XYSeries("Pico de Jitter / Bufferbloat (ms)", false, true);
        this.seriePerdidos = new XYSeries("Sin Respuesta (Timeout / Loss)", false, true);

        this.datasetDispersion = new XYSeriesCollection();
        this.datasetDispersion.addSeries(serieNormales);
        this.datasetDispersion.addSeries(seriePicosJitter);
        this.datasetDispersion.addSeries(seriePerdidos);

        this.chart = ChartFactory.createScatterPlot(
                "Dispersión de Latencia Individual (RTT) vs. Media — Detección de Jitter y Pérdidas",
                "Tiempo Transcurrido (s)",
                "Latencia Individual RTT (ms)",
                datasetDispersion,
                PlotOrientation.VERTICAL,
                true,
                true,
                false
        );
        this.plot = chart.getXYPlot();
        configurarEstiloScatterPlot();

        this.chartPanel = new ChartPanel(chart, true);
        this.chartPanel.setMouseWheelEnabled(true);
        this.chartPanel.setDomainZoomable(true);
        this.chartPanel.setRangeZoomable(true);
        this.chartPanel.setBackground(COLOR_FONDO_EXTERIOR);
        this.chartPanel.setPreferredSize(new Dimension(800, 340));

        inicializarLayoutYControles();
    }

    // =========================================================================
    // CONFIGURACIÓN DEL SCATTER PLOT (XYPlot + FORMAS DISCRETAS DIFERENCIADAS)
    // =========================================================================
    private void configurarEstiloScatterPlot() {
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

        plot.setBackgroundPaint(COLOR_FONDO_PLOT);
        plot.setDomainGridlinePaint(COLOR_GRILLA);
        plot.setRangeGridlinePaint(COLOR_GRILLA);
        plot.setOutlinePaint(COLOR_BORDE_TARJETA);
        plot.setDomainCrosshairVisible(true);
        plot.setRangeCrosshairVisible(true);
        plot.setDomainCrosshairPaint(new Color(148, 163, 184, 130));
        plot.setRangeCrosshairPaint(new Color(148, 163, 184, 130));

        // Eje X: Tiempo (s) o Secuencia (#)
        NumberAxis ejeX = (NumberAxis) plot.getDomainAxis();
        ejeX.setLabel("Tiempo Transcurrido (s)");
        ejeX.setLabelFont(new Font("Segoe UI", Font.BOLD, 12));
        ejeX.setLabelPaint(COLOR_TEXTO_CLARO);
        ejeX.setTickLabelFont(new Font("Consolas", Font.PLAIN, 11));
        ejeX.setTickLabelPaint(COLOR_TEXTO_SEC);
        ejeX.setAxisLinePaint(COLOR_GRILLA);
        ejeX.setTickMarkPaint(COLOR_GRILLA);
        ejeX.setAutoRange(true);
        ejeX.setAutoRangeIncludesZero(true);
        ejeX.setAutoRangeMinimumSize(1.0);
        ejeX.setLowerMargin(0.04);
        ejeX.setUpperMargin(0.05);

        // Eje Y: Latencia individual en ms
        NumberAxis ejeY = (NumberAxis) plot.getRangeAxis();
        ejeY.setLabel("Latencia Individual RTT (ms)");
        ejeY.setLabelFont(new Font("Segoe UI", Font.BOLD, 12));
        ejeY.setLabelPaint(COLOR_LINEA_MEDIA);
        ejeY.setTickLabelFont(new Font("Consolas", Font.PLAIN, 11));
        ejeY.setTickLabelPaint(COLOR_TEXTO_CLARO);
        ejeY.setAxisLinePaint(COLOR_LINEA_MEDIA);
        ejeY.setTickMarkPaint(COLOR_LINEA_MEDIA);
        ejeY.setAutoRange(true);
        ejeY.setAutoRangeIncludesZero(true);
        ejeY.setAutoRangeMinimumSize(10.0);
        ejeY.setLowerMargin(0.08);
        ejeY.setUpperMargin(0.18);

        // Renderizador de dispersión puro: líneas = false, formas discretas = true
        rendererDispersion = new XYLineAndShapeRenderer(false, true);
        rendererDispersion.setUseOutlinePaint(true);
        rendererDispersion.setDrawOutlines(true);

        // Serie 0: Círculos verdes (muestras estables)
        Shape formaNormal = new Ellipse2D.Double(-4.5, -4.5, 9.0, 9.0);
        rendererDispersion.setSeriesShape(0, formaNormal);
        rendererDispersion.setSeriesPaint(0, COLOR_MUESTRA_NORMAL);
        rendererDispersion.setSeriesOutlinePaint(0, new Color(6, 78, 59));
        rendererDispersion.setSeriesOutlineStroke(0, new BasicStroke(1.2f));
        rendererDispersion.setSeriesToolTipGenerator(0, new StandardXYToolTipGenerator(
                "Muestra Estable | X = {1} -> RTT = {2} ms",
                new DecimalFormat("0.00"), new DecimalFormat("0.00")));

        // Serie 1: Rombos ámbar grandes (picos transitorios de jitter)
        Shape formaPico = crearFormaRombo(6.5);
        rendererDispersion.setSeriesShape(1, formaPico);
        rendererDispersion.setSeriesPaint(1, COLOR_PICO_JITTER);
        rendererDispersion.setSeriesOutlinePaint(1, new Color(146, 64, 14));
        rendererDispersion.setSeriesOutlineStroke(1, new BasicStroke(1.4f));
        rendererDispersion.setSeriesToolTipGenerator(1, new StandardXYToolTipGenerator(
                "Pico Transitorio Jitter | X = {1} -> RTT = {2} ms",
                new DecimalFormat("0.00"), new DecimalFormat("0.00")));

        // Serie 2: Cruces rojas (paquetes sin respuesta / timeout)
        Shape formaPerdida = crearFormaCruz(5.5);
        rendererDispersion.setSeriesShape(2, formaPerdida);
        rendererDispersion.setSeriesPaint(2, COLOR_PAQUETE_PERDIDO);
        rendererDispersion.setSeriesOutlinePaint(2, COLOR_PAQUETE_PERDIDO);
        rendererDispersion.setSeriesOutlineStroke(2, new BasicStroke(2.2f));
        rendererDispersion.setSeriesToolTipGenerator(2, new StandardXYToolTipGenerator(
                "PAQUETE SIN RESPUESTA (Timeout / Loss) en X = {1}",
                new DecimalFormat("0.00"), new DecimalFormat("0.00")));

        plot.setRenderer(rendererDispersion);
    }

    private Shape crearFormaRombo(double radio) {
        int r = (int) Math.round(radio);
        return new Polygon(
                new int[]{0, r, 0, -r},
                new int[]{-r, 0, r, 0},
                4
        );
    }

    private Shape crearFormaCruz(double radio) {
        GeneralPath cruz = new GeneralPath();
        cruz.moveTo(-radio, -radio);
        cruz.lineTo(radio, radio);
        cruz.moveTo(-radio, radio);
        cruz.lineTo(radio, -radio);
        return cruz;
    }

    private void inicializarLayoutYControles() {
        setLayout(new BorderLayout(0, 0));
        setBackground(COLOR_FONDO_EXTERIOR);
        setDoubleBuffered(true);
        setBorder(new LineBorder(COLOR_BORDE_TARJETA, 1, true));

        JPanel barraControles = new JPanel(new BorderLayout(8, 0));
        barraControles.setBackground(new Color(20, 30, 52));
        barraControles.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COLOR_BORDE_TARJETA),
                new EmptyBorder(5, 10, 5, 10)
        ));

        JPanel panelOpciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        panelOpciones.setOpaque(false);

        chkMostrarBandaJitter = crearCheckOpcion("Banda ±Jitter", COLOR_LINEA_MEDIA, true);
        chkMostrarUmbralSla = crearCheckOpcion("Umbral SLA (150 ms)", COLOR_PAQUETE_PERDIDO, false);
        chkEjePorSecuencia = crearCheckOpcion("Eje X: Secuencia (#)", COLOR_TEXTO_CLARO, false);

        chkMostrarBandaJitter.addActionListener(e -> reconstruirDispersion());
        chkMostrarUmbralSla.addActionListener(e -> reconstruirDispersion());
        chkEjePorSecuencia.addActionListener(e -> {
            actualizarEtiquetaEjeX();
            reconstruirDispersion();
        });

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

        panelOpciones.add(chkMostrarBandaJitter);
        panelOpciones.add(chkMostrarUmbralSla);
        panelOpciones.add(chkEjePorSecuencia);
        panelOpciones.add(btnRestablecerZoom);

        lblResumenEstadistico = new JLabel(
                "Muestras: 0 | Media: 0.00 ms | σ: 0.00 ms | Jitter: 0.00 ms | Picos: 0 | Perdidos: 0");
        lblResumenEstadistico.setFont(new Font("Consolas", Font.BOLD, 11));
        lblResumenEstadistico.setForeground(COLOR_TEXTO_SEC);

        barraControles.add(panelOpciones, BorderLayout.WEST);
        barraControles.add(lblResumenEstadistico, BorderLayout.EAST);

        add(barraControles, BorderLayout.NORTH);
        add(chartPanel, BorderLayout.CENTER);
    }

    private JCheckBox crearCheckOpcion(String texto, Color colorTexto, boolean seleccionado) {
        JCheckBox chk = new JCheckBox(texto, seleccionado);
        chk.setOpaque(false);
        chk.setFocusPainted(false);
        chk.setForeground(colorTexto);
        chk.setFont(new Font("Segoe UI", Font.BOLD, 11));
        chk.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return chk;
    }

    private void actualizarEtiquetaEjeX() {
        NumberAxis ejeX = (NumberAxis) plot.getDomainAxis();
        if (chkEjePorSecuencia.isSelected()) {
            ejeX.setLabel("Número de Paquete de Sondeo (#)");
            ejeX.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        } else {
            ejeX.setLabel("Tiempo Transcurrido (s)");
            ejeX.setStandardTickUnits(NumberAxis.createStandardTickUnits());
        }
    }

    // =========================================================================
    // API PÚBLICA MVC PARA STREAMING (200 ms) Y RECONSTRUCCIÓN HISTÓRICA (HU-08)
    // =========================================================================
    /**
     * Limpia las series y marcadores para iniciar una nueva sesión de medición.
     */
    public void prepararNuevoEnsayo(String destinoEtiqueta) {
        ejecutarEnEDT(() -> {
            registros.clear();
            rttMediaActual = 0.0;
            jitterAcumuladoActual = 0.0;
            desviacionEstandarActual = 0.0;
            conteoPicosActual = 0;
            conteoPerdidosActual = 0;

            serieNormales.clear();
            seriePicosJitter.clear();
            seriePerdidos.clear();
            plot.clearDomainMarkers();
            plot.clearRangeMarkers();

            String sufijo = (destinoEtiqueta != null && !destinoEtiqueta.isEmpty())
                    ? " [" + destinoEtiqueta + "]"
                    : "";
            chart.setTitle("Dispersión de Latencia Individual (RTT) vs. Media" + sufijo);
            actualizarResumenEstadistico();
        });
    }

    /**
     * Incorpora una muestra discreta de la Fase PING (cada Δt = 200 ms) y
     * actualiza en vivo el scatter plot, la línea base de media y los picos.
     */
    public void registrarMuestraLatencia(int secuenciaPaquete, double tiempoSeg,
            double rttMs, boolean paquetePerdido,
            double rttMediaAcumulada, double jitterAcumulado) {
        ejecutarEnEDT(() -> {
            int seq = (secuenciaPaquete > 0) ? secuenciaPaquete : (registros.size() + 1);
            double tSeg = Math.max(0.0, tiempoSeg);
            double rttSeguro = paquetePerdido ? 0.0 : Math.max(0.0, rttMs);

            // Salto consecutivo |RTT_i - RTT_{i-1}| respecto al último eco válido
            double saltoConsecutivo = 0.0;
            if (!paquetePerdido) {
                for (int i = registros.size() - 1; i >= 0; i--) {
                    if (!registros.get(i).paquetePerdido) {
                        saltoConsecutivo = Math.abs(rttSeguro - registros.get(i).rttMs);
                        break;
                    }
                }
            }

            registros.add(new RegistroLatencia(seq, tSeg, rttSeguro, paquetePerdido, saltoConsecutivo));
            this.rttMediaActual = Math.max(0.0, rttMediaAcumulada);
            this.jitterAcumuladoActual = Math.max(0.0, jitterAcumulado);

            reconstruirDispersion();
        });
    }

    /**
     * Reconstruye retrospectivamente el gráfico de dispersión a partir de la
     * lista de MuestraTelemetria almacenada en MySQL (preparado para HU-08).
     */
    public void cargarSerieHistorica(String tituloDestino, List<MuestraTelemetria> muestras) {
        ejecutarEnEDT(() -> {
            prepararNuevoEnsayo(tituloDestino);
            if (muestras == null || muestras.isEmpty()) {
                return;
            }

            int seq = 0;
            double sumaRtt = 0.0;
            int recibidos = 0;
            double sumaJitter = 0.0;
            double rttAnterior = -1.0;

            for (MuestraTelemetria m : muestras) {
                String etapa = (m.getEtapa() != null) ? m.getEtapa().trim().toUpperCase(Locale.ROOT) : "";
                if (!"PING".equals(etapa)) {
                    continue;
                }
                seq++;
                boolean perdido = m.isPaquetePerdido();
                double rtt = perdido ? 0.0 : Math.max(0.0, m.getLatenciaInstMs());
                double salto = 0.0;

                if (!perdido) {
                    sumaRtt += rtt;
                    recibidos++;
                    if (rttAnterior >= 0.0) {
                        salto = Math.abs(rtt - rttAnterior);
                        sumaJitter += salto;
                    }
                    rttAnterior = rtt;
                }

                registros.add(new RegistroLatencia(
                        seq, Math.max(0.0, m.getTiempoTranscurridoSeg()), rtt, perdido, salto));
            }

            this.rttMediaActual = (recibidos > 0) ? (sumaRtt / recibidos) : 0.0;
            this.jitterAcumuladoActual = (recibidos > 1) ? (sumaJitter / (recibidos - 1)) : 0.0;
            reconstruirDispersion();
        });
    }

    public int getTotalMuestrasRegistradas() {
        return registros.size();
    }

    public int getConteoPicosActual() {
        return conteoPicosActual;
    }

    public int getConteoPerdidosActual() {
        return conteoPerdidosActual;
    }

    public XYPlot getXYPlot() {
        return plot;
    }

    public ChartPanel getChartPanel() {
        return chartPanel;
    }

    // =========================================================================
    // RECLASIFICACIÓN DE PICOS, ESTADÍSTICA Y MARCADORES BASE
    // =========================================================================
    private void reconstruirDispersion() {
        boolean usarSecuencia = chkEjePorSecuencia.isSelected();

        // Calcular media exacta si no llegó externa y desviación estándar poblacional σ
        double suma = 0.0;
        int validas = 0;
        for (RegistroLatencia r : registros) {
            if (!r.paquetePerdido) {
                suma += r.rttMs;
                validas++;
            }
        }
        double media = (rttMediaActual > 0.0) ? rttMediaActual : ((validas > 0) ? (suma / validas) : 0.0);

        double sumaCuadrados = 0.0;
        for (RegistroLatencia r : registros) {
            if (!r.paquetePerdido) {
                double diff = r.rttMs - media;
                sumaCuadrados += diff * diff;
            }
        }
        this.desviacionEstandarActual = (validas > 1) ? Math.sqrt(sumaCuadrados / validas) : 0.0;

        // Umbral adaptativo de pico transitorio
        double umbralDesviacion = Math.max(UMBRAL_DESVIACION_MIN_MS, 1.5 * jitterAcumuladoActual);

        serieNormales.setNotify(false);
        seriePicosJitter.setNotify(false);
        seriePerdidos.setNotify(false);
        try {
            serieNormales.clear();
            seriePicosJitter.clear();
            seriePerdidos.clear();
            plot.clearDomainMarkers();
            plot.clearRangeMarkers();

            conteoPicosActual = 0;
            conteoPerdidosActual = 0;

            for (RegistroLatencia r : registros) {
                double x = usarSecuencia ? r.secuencia : r.tiempoSeg;
                if (r.paquetePerdido) {
                    conteoPerdidosActual++;
                    seriePerdidos.add(x, 0.0, false);
                    agregarMarcadorPerdidaVertical(x);
                } else {
                    boolean esPico = (validas >= 2 && Math.abs(r.rttMs - media) > umbralDesviacion)
                            || (r.saltoConsecutivoMs > UMBRAL_SALTO_JITTER_MS)
                            || (r.rttMs > UMBRAL_SLA_LATENCIA_MS);
                    if (esPico) {
                        conteoPicosActual++;
                        seriePicosJitter.add(x, r.rttMs, false);
                    } else {
                        serieNormales.add(x, r.rttMs, false);
                    }
                }
            }

            // Banda ±Jitter alrededor de la media
            if (chkMostrarBandaJitter.isSelected() && media > 0.0 && jitterAcumuladoActual > 0.0) {
                double inf = Math.max(0.0, media - jitterAcumuladoActual);
                double sup = media + jitterAcumuladoActual;
                IntervalMarker banda = new IntervalMarker(inf, sup);
                banda.setPaint(COLOR_BANDA_JITTER);
                banda.setLabel(String.format(Locale.US, "Banda ±Jitter (%.2f ms)", jitterAcumuladoActual));
                banda.setLabelFont(new Font("Segoe UI", Font.ITALIC, 10));
                banda.setLabelPaint(new Color(125, 211, 252));
                banda.setLabelAnchor(RectangleAnchor.TOP_LEFT);
                banda.setLabelTextAnchor(TextAnchor.TOP_LEFT);
                banda.setLabelOffset(new RectangleInsets(2, 6, 0, 0));
                plot.addRangeMarker(banda, Layer.BACKGROUND);
            }

            // Línea base de Latencia Media (RTT promedio)
            if (media > 0.0) {
                ValueMarker lineaMedia = new ValueMarker(media);
                lineaMedia.setPaint(COLOR_LINEA_MEDIA);
                lineaMedia.setStroke(new BasicStroke(
                        2.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                        10.0f, new float[]{8.0f, 4.0f}, 0.0f));
                lineaMedia.setLabel(String.format(Locale.US, "Media RTT: %.2f ms", media));
                lineaMedia.setLabelFont(new Font("Consolas", Font.BOLD, 11));
                lineaMedia.setLabelPaint(COLOR_LINEA_MEDIA);
                lineaMedia.setLabelAnchor(RectangleAnchor.TOP_RIGHT);
                lineaMedia.setLabelTextAnchor(TextAnchor.BOTTOM_RIGHT);
                lineaMedia.setLabelOffset(new RectangleInsets(0, 0, 2, 6));
                plot.addRangeMarker(lineaMedia, Layer.FOREGROUND);
            }

            // Umbral crítico SLA opcional (150 ms)
            if (chkMostrarUmbralSla.isSelected()) {
                ValueMarker lineaSla = new ValueMarker(UMBRAL_SLA_LATENCIA_MS);
                lineaSla.setPaint(COLOR_LINEA_SLA);
                lineaSla.setStroke(new BasicStroke(
                        1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                        10.0f, new float[]{4.0f, 4.0f}, 0.0f));
                lineaSla.setLabel("Umbral Crítico SLA (150 ms)");
                lineaSla.setLabelFont(new Font("Segoe UI", Font.BOLD, 10));
                lineaSla.setLabelPaint(COLOR_PAQUETE_PERDIDO);
                lineaSla.setLabelAnchor(RectangleAnchor.TOP_RIGHT);
                lineaSla.setLabelTextAnchor(TextAnchor.BOTTOM_RIGHT);
                plot.addRangeMarker(lineaSla, Layer.FOREGROUND);
            }

            actualizarResumenEstadistico();
        } finally {
            serieNormales.setNotify(true);
            seriePicosJitter.setNotify(true);
            seriePerdidos.setNotify(true);
        }
    }

    private void agregarMarcadorPerdidaVertical(double xValor) {
        ValueMarker marker = new ValueMarker(xValor);
        marker.setPaint(new Color(COLOR_PAQUETE_PERDIDO.getRed(),
                COLOR_PAQUETE_PERDIDO.getGreen(), COLOR_PAQUETE_PERDIDO.getBlue(), 165));
        marker.setStroke(new BasicStroke(
                1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, new float[]{3.0f, 3.0f}, 0.0f));
        marker.setLabel("LOSS");
        marker.setLabelFont(new Font("Segoe UI", Font.BOLD, 9));
        marker.setLabelPaint(COLOR_PAQUETE_PERDIDO);
        marker.setLabelAnchor(RectangleAnchor.TOP_LEFT);
        marker.setLabelTextAnchor(TextAnchor.TOP_LEFT);
        plot.addDomainMarker(marker, Layer.FOREGROUND);
    }

    private void actualizarResumenEstadistico() {
        double pctPerdida = registros.isEmpty()
                ? 0.0 : (conteoPerdidosActual * 100.0) / registros.size();
        lblResumenEstadistico.setText(String.format(Locale.US,
                "Muestras: %d | Media: %.2f ms | σ: %.2f ms | Jitter: %.2f ms | Picos: %d | Perdidos: %d (%.1f%%)",
                registros.size(), rttMediaActual, desviacionEstandarActual,
                jitterAcumuladoActual, conteoPicosActual, conteoPerdidosActual, pctPerdida));
    }

    private void ejecutarEnEDT(Runnable accion) {
        if (SwingUtilities.isEventDispatchThread()) {
            accion.run();
        } else {
            SwingUtilities.invokeLater(accion);
        }
    }

    private static class RegistroLatencia {

        final int secuencia;
        final double tiempoSeg;
        final double rttMs;
        final boolean paquetePerdido;
        final double saltoConsecutivoMs;

        RegistroLatencia(int secuencia, double tiempoSeg, double rttMs,
                boolean paquetePerdido, double saltoConsecutivoMs) {
            this.secuencia = secuencia;
            this.tiempoSeg = tiempoSeg;
            this.rttMs = rttMs;
            this.paquetePerdido = paquetePerdido;
            this.saltoConsecutivoMs = saltoConsecutivoMs;
        }
    }

    // =========================================================================
    // PRUEBA VISUAL AISLADA DE TAREA #28 (Shift + F6 en NetBeans)
    // =========================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame marco = new JFrame("QA Visual Tarea #28 (HU-06) - Scatter Plot de Latencia vs. Media");
            marco.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            marco.setLayout(new BorderLayout(8, 8));
            marco.getContentPane().setBackground(new Color(241, 245, 249));

            PanelDispersionLatencia scatter = new PanelDispersionLatencia();
            marco.add(scatter, BorderLayout.CENTER);

            JButton btnSimular = crearBotonQA("► Simular 25 Paquetes (con Picos y Pérdidas)", new Color(25, 135, 84));
            JButton btnPerdidaTotal = crearBotonQA("► Simular 100% Pérdida", new Color(211, 47, 47));
            JButton btnLimpiar = crearBotonQA("■ Limpiar", new Color(71, 85, 105));

            final Timer[] simTimer = new Timer[1];

            btnSimular.addActionListener(e -> {
                if (simTimer[0] != null && simTimer[0].isRunning()) {
                    simTimer[0].stop();
                }
                scatter.prepararNuevoEnsayo("speed.cloudflare.com:443 [QA-28]");

                // Serie realista con base ~29 ms, picos de bufferbloat y 2 paquetes perdidos (-1)
                final double[] muestrasSim = {
                    26.4, 28.1, 31.2, 27.8, 29.5,
                    118.6, 30.1, -1.0, 27.4, 28.9,
                    32.0, 26.8, 174.3, 33.4, 29.1,
                    28.2, -1.0, 30.7, 27.9, 89.5,
                    29.8, 28.4, 27.1, 30.2, 28.6
                };
                final int[] idx = {0};
                final double[] suma = {0.0};
                final double[] sumaJit = {0.0};
                final double[] ant = {-1.0};
                final int[] rec = {0};

                simTimer[0] = new Timer(200, ev -> {
                    int i = idx[0]++;
                    if (i >= muestrasSim.length) {
                        ((Timer) ev.getSource()).stop();
                        return;
                    }
                    boolean perdido = muestrasSim[i] < 0;
                    double rtt = perdido ? 0.0 : muestrasSim[i];
                    if (!perdido) {
                        suma[0] += rtt;
                        rec[0]++;
                        if (ant[0] >= 0.0) {
                            sumaJit[0] += Math.abs(rtt - ant[0]);
                        }
                        ant[0] = rtt;
                    }
                    double media = (rec[0] > 0) ? (suma[0] / rec[0]) : 0.0;
                    double jit = (rec[0] > 1) ? (sumaJit[0] / (rec[0] - 1)) : 0.0;
                    scatter.registrarMuestraLatencia(i + 1, i * 0.2, rtt, perdido, media, jit);
                });
                simTimer[0].start();
            });

            btnPerdidaTotal.addActionListener(e -> {
                if (simTimer[0] != null && simTimer[0].isRunning()) {
                    simTimer[0].stop();
                }
                scatter.prepararNuevoEnsayo("10.255.255.1:81 [Sin Respuesta]");
                for (int i = 0; i < 10; i++) {
                    scatter.registrarMuestraLatencia(i + 1, i * 0.2, 0.0, true, 0.0, 0.0);
                }
            });

            btnLimpiar.addActionListener(e -> {
                if (simTimer[0] != null && simTimer[0].isRunning()) {
                    simTimer[0].stop();
                }
                scatter.prepararNuevoEnsayo("En espera");
            });

            JPanel barraSur = new JPanel();
            barraSur.setOpaque(false);
            barraSur.add(btnSimular);
            barraSur.add(btnPerdidaTotal);
            barraSur.add(btnLimpiar);
            marco.add(barraSur, BorderLayout.SOUTH);

            marco.setSize(1060, 540);
            marco.setLocationRelativeTo(null);
            marco.setVisible(true);
        });
    }

    private static JButton crearBotonQA(String texto, Color fondo) {
        JButton b = new JButton(texto);
        b.setContentAreaFilled(false);
        b.setOpaque(true);
        b.setBackground(fondo);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(new Font("Segoe UI", Font.BOLD, 12));
        return b;
    }
}
