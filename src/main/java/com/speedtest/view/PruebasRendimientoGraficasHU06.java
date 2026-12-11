package com.speedtest.view;

import com.speedtest.network.ClasificadorQoS;
import com.speedtest.network.ClasificadorQoS.ResultadoDiagnosticoQoS;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.ui.Layer;
import org.jfree.data.Range;
import org.jfree.data.xy.XYDataset;

/**
 * Tarea #30 (HU-06 / RF-VIS-02, RF-VIS-03, RF-VIS-04): Suite de pruebas de caja
 * negra para validar rendimiento visual con conjuntos densos de muestras,
 * escalado automático de ejes, vaciado limpio de curvas entre ensayos,
 * consistencia matemática de datos gráficos y ausencia de congelamiento del
 * EDT.
 *
 * Ejecutar directamente con Shift + F6 en Apache NetBeans 22.
 */
public class PruebasRendimientoGraficasHU06 extends JFrame {

    // Parámetros de estrés y criterios de aceptación cuantitativos
    private static final int PERIODO_INYECCION_DENSA_MS = 25; // 40 Hz (8x sobre los 5 Hz nominales)
    private static final int PERIODO_WATCHDOG_MS = 50;        // Monitor de salud del EDT a 20 Hz
    private static final double UMBRAL_EDT_PROMEDIO_MS = 25.0;
    private static final double UMBRAL_EDT_MAXIMO_MS = 120.0;

    // Paleta institucional (botones sólidos compatibles con Windows 11)
    private static final Color COLOR_HEADER_BG = new Color(24, 43, 73);
    private static final Color COLOR_FONDO = new Color(245, 247, 250);
    private static final Color COLOR_VERDE = new Color(25, 135, 84);
    private static final Color COLOR_AZUL = new Color(13, 110, 253);
    private static final Color COLOR_NARANJA = new Color(217, 119, 6);
    private static final Color COLOR_VIOLETA = new Color(109, 40, 217);
    private static final Color COLOR_ROJO = new Color(211, 47, 47);
    private static final Color COLOR_OSCURO = new Color(44, 62, 80);

    // Vista real de producción bajo prueba de caja negra
    private final PanelMonitoreoQoS panelBajoPrueba;
    private final ClasificadorQoS clasificadorQoS;

    // Botonera QA
    private JButton btnEjecutarSuite4de4;
    private JButton btnCaso1DensoEDT;
    private JButton btnCaso2Autoescalado;
    private JButton btnCaso3Vaciado;
    private JButton btnCaso4Consistencia;
    private JButton btnDetener;

    // Controles táctiles para confirmar reactividad del EDT en caliente
    private JButton btnClicReactividad;
    private JSlider sliderFluidez;
    private JLabel lblEstadoTactil;

    // Indicadores del Watchdog del EDT y estado global
    private JLabel lblEdtActual;
    private JLabel lblEdtPromedio;
    private JLabel lblEdtMaximo;
    private JLabel lblPuntosGraficados;
    private JLabel lblVeredictoQA;

    // Planificadores fuera del EDT
    private final ScheduledExecutorService ejecutorInyeccion;
    private final ScheduledExecutorService ejecutorWatchdog;
    private ScheduledFuture<?> tareaInyeccionActiva;
    private ScheduledFuture<?> tareaWatchdogActiva;

    private final AtomicBoolean pruebaEnCurso = new AtomicBoolean(false);
    private final AtomicBoolean suiteEnCurso = new AtomicBoolean(false);

    // Contadores del Watchdog del EDT
    private final AtomicInteger watchdogMuestras = new AtomicInteger(0);
    private final AtomicInteger watchdogBloqueos = new AtomicInteger(0);
    private final AtomicLong watchdogSumaMicros = new AtomicLong(0);
    private final AtomicLong watchdogMaxMicros = new AtomicLong(0);
    private final AtomicInteger contadorClics = new AtomicInteger(0);

    // Resultados de los 4 casos QA de la Tarea #30
    private boolean pasoCaso1 = false;
    private boolean pasoCaso2 = false;
    private boolean pasoCaso3 = false;
    private boolean pasoCaso4 = false;

    public PruebasRendimientoGraficasHU06() {
        this.panelBajoPrueba = new PanelMonitoreoQoS();
        this.clasificadorQoS = new ClasificadorQoS();
        this.ejecutorInyeccion = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "QA30-Inyector-Denso");
            t.setDaemon(true);
            return t;
        });
        this.ejecutorWatchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "QA30-Watchdog-EDT");
            t.setDaemon(true);
            return t;
        });

        inicializarInterfazQA();
        iniciarWatchdogEDT();
    }

    private void inicializarInterfazQA() {
        setTitle("QA Tarea #30 (HU-06) - Rendimiento Visual, Autoescalado de Ejes y Consistencia Gráfica");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 760));
        getContentPane().setLayout(new BorderLayout(0, 6));
        getContentPane().setBackground(COLOR_FONDO);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                liberarRecursos();
            }
        });

        // 1. CABECERA Y BOTONERA DE LOS 4 CASOS DE CAJA NEGRA
        JPanel panelCabecera = new JPanel(new BorderLayout(0, 6));
        panelCabecera.setBackground(COLOR_HEADER_BG);
        panelCabecera.setBorder(new EmptyBorder(8, 14, 8, 14));

        JLabel lblTitulo = new JLabel("BANCO QA TAREA #30 (HU-06) | Estrés Gráfico (40 Hz), Autoescalado, Vaciado y Consistencia");
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblTitulo.setForeground(Color.WHITE);

        lblVeredictoQA = new JLabel("Estado QA: LISTO (Pulse [► Ejecutar Suite QA 4/4] para auditar HU-06)");
        lblVeredictoQA.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblVeredictoQA.setForeground(new Color(85, 239, 196));

        JPanel filaTitulo = new JPanel(new BorderLayout());
        filaTitulo.setOpaque(false);
        filaTitulo.add(lblTitulo, BorderLayout.WEST);
        filaTitulo.add(lblVeredictoQA, BorderLayout.EAST);

        JPanel barraBotones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        barraBotones.setOpaque(false);

        btnEjecutarSuite4de4 = crearBotonSolido("► Ejecutar Suite QA (4/4)", COLOR_VERDE, new Dimension(195, 30));
        btnCaso1DensoEDT = crearBotonSolido("[1] Carga Densa 40 Hz", COLOR_AZUL, new Dimension(165, 30));
        btnCaso2Autoescalado = crearBotonSolido("[2] Autoescalado Ejes", COLOR_AZUL, new Dimension(165, 30));
        btnCaso3Vaciado = crearBotonSolido("[3] Vaciado Entre Tests", COLOR_NARANJA, new Dimension(170, 30));
        btnCaso4Consistencia = crearBotonSolido("[4] Consistencia Radar/Scatter", COLOR_VIOLETA, new Dimension(205, 30));
        btnDetener = crearBotonSolido("■ Detener", COLOR_ROJO, new Dimension(105, 30));
        btnDetener.setEnabled(false);

        btnEjecutarSuite4de4.addActionListener(e -> ejecutarSuiteCompleta());
        btnCaso1DensoEDT.addActionListener(e -> ejecutarCaso1CargaDensaYEDT(null));
        btnCaso2Autoescalado.addActionListener(e -> ejecutarCaso2AutoescaladoEjes(null));
        btnCaso3Vaciado.addActionListener(e -> ejecutarCaso3VaciadoEntreEnsayos(null));
        btnCaso4Consistencia.addActionListener(e -> ejecutarCaso4ConsistenciaDatosGraficos(null));
        btnDetener.addActionListener(e -> detenerPruebaActiva());

        barraBotones.add(btnEjecutarSuite4de4);
        barraBotones.add(btnCaso1DensoEDT);
        barraBotones.add(btnCaso2Autoescalado);
        barraBotones.add(btnCaso3Vaciado);
        barraBotones.add(btnCaso4Consistencia);
        barraBotones.add(btnDetener);

        panelCabecera.add(filaTitulo, BorderLayout.NORTH);
        panelCabecera.add(barraBotones, BorderLayout.SOUTH);

        // 2. BARRA DE SALUD DEL EDT Y CONTROLES TÁCTILES EN CALIENTE
        JPanel panelMonitor = new JPanel(new BorderLayout(10, 0));
        panelMonitor.setBackground(Color.WHITE);
        panelMonitor.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(200, 210, 222), 1),
                new EmptyBorder(6, 12, 6, 12)
        ));

        JPanel gridEdt = new JPanel(new GridLayout(1, 4, 8, 0));
        gridEdt.setOpaque(false);

        lblEdtActual = crearEtiquetaMetrica("EDT Actual: 0.00 ms");
        lblEdtPromedio = crearEtiquetaMetrica("EDT Prom: 0.00 ms");
        lblEdtMaximo = crearEtiquetaMetrica("EDT Máx: 0.00 ms");
        lblPuntosGraficados = crearEtiquetaMetrica("Puntos 2D: 0");

        gridEdt.add(lblEdtActual);
        gridEdt.add(lblEdtPromedio);
        gridEdt.add(lblEdtMaximo);
        gridEdt.add(lblPuntosGraficados);

        JPanel panelTactil = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panelTactil.setOpaque(false);

        btnClicReactividad = crearBotonSolido("Probar Clic EDT (0)", COLOR_OSCURO, new Dimension(150, 26));
        btnClicReactividad.addActionListener(e -> {
            int n = contadorClics.incrementAndGet();
            btnClicReactividad.setText("Probar Clic EDT (" + n + ")");
            lblEstadoTactil.setText("Clic #" + n + " respondido sin bloqueo");
            lblEstadoTactil.setForeground(COLOR_VERDE);
        });

        sliderFluidez = new JSlider(0, 100, 50);
        sliderFluidez.setPreferredSize(new Dimension(115, 24));
        sliderFluidez.setOpaque(false);
        sliderFluidez.setToolTipText("Deslice durante la inyección densa para comprobar fluidez en el EDT.");
        sliderFluidez.addChangeListener(e -> {
            lblEstadoTactil.setText("Slider fluido: " + sliderFluidez.getValue() + "%");
            lblEstadoTactil.setForeground(COLOR_AZUL);
        });

        lblEstadoTactil = new JLabel("Opere el slider o botón durante el trazado");
        lblEstadoTactil.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblEstadoTactil.setForeground(new Color(100, 116, 139));

        panelTactil.add(btnClicReactividad);
        panelTactil.add(sliderFluidez);
        panelTactil.add(lblEstadoTactil);

        panelMonitor.add(gridEdt, BorderLayout.WEST);
        panelMonitor.add(panelTactil, BorderLayout.EAST);

        // Posicionar inicialmente en la pestaña 2 (Curvas 2D Sincronizadas HU-06)
        panelBajoPrueba.getPestanasVisualizacion().setSelectedIndex(1);

        JPanel cuerpo = new JPanel(new BorderLayout(0, 6));
        cuerpo.setOpaque(false);
        cuerpo.setBorder(new EmptyBorder(0, 8, 8, 8));
        cuerpo.add(panelMonitor, BorderLayout.NORTH);
        cuerpo.add(panelBajoPrueba, BorderLayout.CENTER);

        getContentPane().add(panelCabecera, BorderLayout.NORTH);
        getContentPane().add(cuerpo, BorderLayout.CENTER);

        pack();
        setSize(1260, 820);
        setLocationRelativeTo(null);
    }

    private JButton crearBotonSolido(String texto, Color fondo, Dimension dim) {
        JButton b = new JButton(texto);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBackground(fondo);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(true);
        b.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(fondo.darker(), 1, true),
                new EmptyBorder(3, 8, 3, 8)
        ));
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(dim);
        return b;
    }

    private JLabel crearEtiquetaMetrica(String texto) {
        JLabel l = new JLabel(texto, SwingConstants.CENTER);
        l.setFont(new Font("Consolas", Font.BOLD, 12));
        l.setForeground(new Color(30, 41, 59));
        l.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(220, 226, 234), 1, true),
                new EmptyBorder(4, 8, 4, 8)
        ));
        return l;
    }

    private void configurarBotones(boolean ejecutando) {
        SwingUtilities.invokeLater(() -> {
            btnEjecutarSuite4de4.setEnabled(!ejecutando);
            btnCaso1DensoEDT.setEnabled(!ejecutando);
            btnCaso2Autoescalado.setEnabled(!ejecutando);
            btnCaso3Vaciado.setEnabled(!ejecutando);
            btnCaso4Consistencia.setEnabled(!ejecutando);
            btnDetener.setEnabled(ejecutando);
        });
    }

    // =========================================================================
    // WATCHDOG DE SALUD DEL EVENT DISPATCH THREAD (CADA 50 MS)
    // =========================================================================
    private void iniciarWatchdogEDT() {
        tareaWatchdogActiva = ejecutorWatchdog.scheduleAtFixedRate(() -> {
            final long tEnvio = System.nanoTime();
            SwingUtilities.invokeLater(() -> {
                long micros = Math.max(1L, (System.nanoTime() - tEnvio) / 1_000L);
                int n = watchdogMuestras.incrementAndGet();
                long suma = watchdogSumaMicros.addAndGet(micros);
                watchdogMaxMicros.accumulateAndGet(micros, Math::max);

                double actualMs = micros / 1000.0;
                double promMs = (suma / (double) n) / 1000.0;
                double maxMs = watchdogMaxMicros.get() / 1000.0;

                if (actualMs > UMBRAL_EDT_MAXIMO_MS) {
                    watchdogBloqueos.incrementAndGet();
                }

                lblEdtActual.setText(String.format(Locale.US, "EDT Actual: %.2f ms", actualMs));
                lblEdtPromedio.setText(String.format(Locale.US, "EDT Prom: %.2f ms", promMs));
                lblEdtMaximo.setText(String.format(Locale.US, "EDT Máx: %.2f ms", maxMs));
                lblEdtMaximo.setForeground(maxMs <= UMBRAL_EDT_MAXIMO_MS ? COLOR_VERDE : COLOR_ROJO);
            });
        }, 150, PERIODO_WATCHDOG_MS, TimeUnit.MILLISECONDS);
    }

    private void reiniciarWatchdog() {
        watchdogMuestras.set(0);
        watchdogBloqueos.set(0);
        watchdogSumaMicros.set(0);
        watchdogMaxMicros.set(0);
    }

    // =========================================================================
    // ORQUESTADOR DE SUITE COMPLETA (4/4 CASOS DE CAJA NEGRA)
    // =========================================================================
    private void ejecutarSuiteCompleta() {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        suiteEnCurso.set(true);
        pasoCaso1 = false;
        pasoCaso2 = false;
        pasoCaso3 = false;
        pasoCaso4 = false;
        configurarBotones(true);

        panelBajoPrueba.limpiarBitacora();
        log("========================================================================================");
        log(" SUITE AUTOMATIZADA DE CAJA NEGRA — TAREA #30 (HU-06: GRAFICACIÓN 2D, SCATTER Y RADAR)");
        log("========================================================================================");

        pruebaEnCurso.set(false);
        ejecutarCaso1CargaDensaYEDT(() -> {
            if (!suiteEnCurso.get()) {
                return;
            }
            ejecutarCaso2AutoescaladoEjes(() -> {
                if (!suiteEnCurso.get()) {
                    return;
                }
                ejecutarCaso3VaciadoEntreEnsayos(() -> {
                    if (!suiteEnCurso.get()) {
                        return;
                    }
                    ejecutarCaso4ConsistenciaDatosGraficos(this::publicarDictamenFinalSuite);
                });
            });
        });
    }

    // =========================================================================
    // CASO QA-1: INYECCIÓN DENSA EN TIEMPO REAL (300 MUESTRAS A 40 HZ) + EDT
    // =========================================================================
    private void ejecutarCaso1CargaDensaYEDT(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotones(true);
        reiniciarWatchdog();

        final int nPing = 60;
        final int nDown = 120;
        final int nUp = 120;
        final int totalMuestras = nPing + nDown + nUp;

        SwingUtilities.invokeLater(() -> {
            lblVeredictoQA.setText("Caso QA-1 (1/4): Inyectando 300 muestras densas a 40 Hz (Pestañas 2, 3 y 4)...");
            lblVeredictoQA.setForeground(new Color(251, 191, 36));
            panelBajoPrueba.prepararNuevoEnsayo("qa-denso-40hz.local", 443, nPing, 6000);
            panelBajoPrueba.getPestanasVisualizacion().setSelectedIndex(1); // Pestaña 2: Curvas 2D
            log("\n[CASO QA-1] RENDIMIENTO VISUAL CON CONJUNTO DENSO (300 MUESTRAS A 40 Hz / 25 ms):");
        });

        final AtomicInteger tick = new AtomicInteger(0);
        final double[] sumaRtt = {0.0};
        final double[] sumaJit = {0.0};
        final double[] rttAnterior = {-1.0};
        final int[] recibidos = {0};

        tareaInyeccionActiva = ejecutorInyeccion.scheduleAtFixedRate(() -> {
            int k = tick.incrementAndGet();
            if (k > totalMuestras) {
                detenerSoloInyeccion();
                ejecutorInyeccion.schedule(() -> SwingUtilities.invokeLater(() -> {
                    PanelGraficaTemporalDual g2d = panelBajoPrueba.getPanelGraficaTemporalDual();
                    PanelDispersionLatencia scat = panelBajoPrueba.getPanelDispersionLatencia();
                    XYPlot plot2d = g2d.getXYPlot();

                    int ptsTotales = g2d.getTotalPuntosRegistrados();
                    int ptsDown = plot2d.getDataset(0).getItemCount(0);
                    int ptsUp = plot2d.getDataset(0).getItemCount(1);
                    int ptsLat = plot2d.getDataset(1).getItemCount(0);
                    int ptsScat = scat.getTotalMuestrasRegistradas();

                    double edtProm = obtenerEdtPromedioMs();
                    double edtMax = obtenerEdtMaximoMs();
                    int bloqueos = watchdogBloqueos.get();

                    boolean cardinalidadOk = (ptsTotales == totalMuestras)
                            && (ptsDown == nDown) && (ptsUp == nUp)
                            && (ptsLat == nPing) && (ptsScat == nPing);
                    boolean edtFluidoOk = (edtProm <= UMBRAL_EDT_PROMEDIO_MS)
                            && (edtMax <= UMBRAL_EDT_MAXIMO_MS) && (bloqueos == 0);

                    pasoCaso1 = cardinalidadOk && edtFluidoOk;

                    log(String.format(Locale.US,
                            "  • Puntos trazados -> 2D=%d (Ping=%d, Down=%d, Up=%d) | Scatter=%d [%s]",
                            ptsTotales, ptsLat, ptsDown, ptsUp, ptsScat, cardinalidadOk ? "OK" : "ERROR"));
                    log(String.format(Locale.US,
                            "  • Salud del EDT bajo 40 Hz -> Prom=%.2f ms (<=%.0f) | Máx=%.2f ms (<=%.0f) | Bloqueos=%d -> [%s]",
                            edtProm, UMBRAL_EDT_PROMEDIO_MS, edtMax, UMBRAL_EDT_MAXIMO_MS, bloqueos,
                            pasoCaso1 ? "APROBADO" : "FALLIDO"));

                    pruebaEnCurso.set(false);
                    if (alTerminar != null) {
                        alTerminar.run();
                    } else {
                        configurarBotones(false);
                        mostrarVeredictoIndividual("Caso QA-1", pasoCaso1);
                    }
                }), 200, TimeUnit.MILLISECONDS);
                return;
            }

            if (k <= nPing) {
                boolean perdido = (k == 18 || k == 42);
                double rtt = perdido ? 0.0 : (24.0 + 12.0 * Math.sin(k * 0.45) + (k == 30 ? 95.0 : 0.0));
                if (!perdido) {
                    sumaRtt[0] += rtt;
                    recibidos[0]++;
                    if (rttAnterior[0] >= 0.0) {
                        sumaJit[0] += Math.abs(rtt - rttAnterior[0]);
                    }
                    rttAnterior[0] = rtt;
                }
                double rttProm = (recibidos[0] > 0) ? (sumaRtt[0] / recibidos[0]) : 0.0;
                double jitProm = (recibidos[0] > 1) ? (sumaJit[0] / (recibidos[0] - 1)) : 0.0;
                double tSeg = (k - 1) * 0.2;

                SwingUtilities.invokeLater(() -> {
                    panelBajoPrueba.getPanelGraficaTemporalDual().registrarMuestraPing(tSeg, rtt, perdido, rttProm);
                    panelBajoPrueba.getPanelDispersionLatencia().registrarMuestraLatencia(k, tSeg, rtt, perdido, rttProm, jitProm);
                    lblPuntosGraficados.setText("Puntos 2D: " + panelBajoPrueba.getPanelGraficaTemporalDual().getTotalPuntosRegistrados());
                });
            } else if (k <= nPing + nDown) {
                int idx = k - nPing;
                double vel = 65.0 + 48.0 * Math.sin(idx * 0.18) + (idx * 0.35);
                double tSeg = idx * 0.2;

                SwingUtilities.invokeLater(() -> {
                    if (idx == 1) {
                        panelBajoPrueba.getPanelGraficaTemporalDual().marcarInicioFaseDescarga();
                    }
                    panelBajoPrueba.getPanelGraficaTemporalDual().registrarMuestraDescarga(tSeg, vel);
                    lblPuntosGraficados.setText("Puntos 2D: " + panelBajoPrueba.getPanelGraficaTemporalDual().getTotalPuntosRegistrados());
                });
            } else {
                int idx = k - nPing - nDown;
                double vel = 28.0 + 19.0 * Math.cos(idx * 0.22) + (idx * 0.15);
                double tSeg = idx * 0.2;

                SwingUtilities.invokeLater(() -> {
                    if (idx == 1) {
                        panelBajoPrueba.getPanelGraficaTemporalDual().marcarInicioFaseSubida();
                    }
                    panelBajoPrueba.getPanelGraficaTemporalDual().registrarMuestraSubida(tSeg, vel);
                    lblPuntosGraficados.setText("Puntos 2D: " + panelBajoPrueba.getPanelGraficaTemporalDual().getTotalPuntosRegistrados());
                    if (idx == nUp) {
                        ResultadoDiagnosticoQoS diag = clasificadorQoS.evaluarCalidadEnlace(112.0, 42.0, 26.5, 6.2, 3.3);
                        panelBajoPrueba.getPanelRadarQoS().mostrarDiagnosticoFinal(diag);
                    }
                });
            }
        }, 0, PERIODO_INYECCION_DENSA_MS, TimeUnit.MILLISECONDS);
    }

    // =========================================================================
    // CASO QA-2: ESCALADO AUTOMÁTICO DE EJES (RANGO BAJO -> GIGABIT / CONGESTIÓN)
    // =========================================================================
    private void ejecutarCaso2AutoescaladoEjes(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotones(true);

        SwingUtilities.invokeLater(() -> {
            lblVeredictoQA.setText("Caso QA-2 (2/4): Verificando autoescalado dinámico (Bajo -> Gigabit/420 ms)...");
            lblVeredictoQA.setForeground(new Color(251, 191, 36));
            panelBajoPrueba.prepararNuevoEnsayo("qa-autoescalado.local", 443, 20, 4000);
            panelBajoPrueba.getPestanasVisualizacion().setSelectedIndex(1);
            log("\n[CASO QA-2] VERIFICACIÓN DE AUTOESCALADO DINÁMICO DE EJES (X, Y1 Mbps, Y2 ms, Scatter Y):");

            PanelGraficaTemporalDual g2d = panelBajoPrueba.getPanelGraficaTemporalDual();
            PanelDispersionLatencia scat = panelBajoPrueba.getPanelDispersionLatencia();

            // Etapa 2A: Perfil de baja amplitud (~5 ms RTT, ~8 Mbps Down, ~4 Mbps Up)
            for (int i = 1; i <= 10; i++) {
                double rtt = 4.5 + (i % 3) * 0.4;
                g2d.registrarMuestraPing((i - 1) * 0.2, rtt, false, 4.9);
                scat.registrarMuestraLatencia(i, (i - 1) * 0.2, rtt, false, 4.9, 0.4);
            }
            g2d.marcarInicioFaseDescarga();
            for (int i = 1; i <= 10; i++) {
                g2d.registrarMuestraDescarga(i * 0.2, 7.5 + (i % 4) * 0.5);
            }
            g2d.marcarInicioFaseSubida();
            for (int i = 1; i <= 10; i++) {
                g2d.registrarMuestraSubida(i * 0.2, 3.8 + (i % 3) * 0.3);
            }

            // Capturar rangos en escala baja
            Range rangoXBajo = g2d.getXYPlot().getDomainAxis().getRange();
            Range rangoY1Bajo = g2d.getXYPlot().getRangeAxis(0).getRange();
            Range rangoY2Bajo = g2d.getXYPlot().getRangeAxis(1).getRange();
            Range rangoScatBajo = scat.getXYPlot().getRangeAxis().getRange();

            log(String.format(Locale.US,
                    "  • Escala inicial (perfil bajo) -> X:[0..%.2f s] | Y1:[%.1f..%.1f Mbps] | Y2:[%.1f..%.1f ms] | Scatter Y:[%.1f..%.1f ms]",
                    rangoXBajo.getUpperBound(),
                    rangoY1Bajo.getLowerBound(), rangoY1Bajo.getUpperBound(),
                    rangoY2Bajo.getLowerBound(), rangoY2Bajo.getUpperBound(),
                    rangoScatBajo.getLowerBound(), rangoScatBajo.getUpperBound()));

            // Etapa 2B: Inyectar escalón extremo (850 Mbps Down, 420 Mbps Up, picos de 420 ms RTT)
            ejecutorInyeccion.schedule(() -> SwingUtilities.invokeLater(() -> {
                for (int i = 11; i <= 20; i++) {
                    boolean perdido = (i == 16);
                    double rtt = perdido ? 0.0 : (i == 15 ? 420.0 : 185.0 + (i * 5.0));
                    g2d.registrarMuestraPing((i - 1) * 0.2, rtt, perdido, 130.0);
                    scat.registrarMuestraLatencia(i, (i - 1) * 0.2, rtt, perdido, 130.0, 58.0);
                }
                for (int i = 11; i <= 35; i++) {
                    double velDown = (i == 30) ? 850.0 : (320.0 + i * 14.0);
                    g2d.registrarMuestraDescarga(i * 0.2, velDown);
                }
                for (int i = 11; i <= 25; i++) {
                    g2d.registrarMuestraSubida(i * 0.2, 240.0 + i * 7.2);
                }
                lblPuntosGraficados.setText("Puntos 2D: " + g2d.getTotalPuntosRegistrados());

                // Auditar expansión dinámica tras 250 ms
                ejecutorInyeccion.schedule(() -> SwingUtilities.invokeLater(() -> {
                    Range rangoXAlto = g2d.getXYPlot().getDomainAxis().getRange();
                    Range rangoY1Alto = g2d.getXYPlot().getRangeAxis(0).getRange();
                    Range rangoY2Alto = g2d.getXYPlot().getRangeAxis(1).getRange();
                    Range rangoScatAlto = scat.getXYPlot().getRangeAxis().getRange();

                    boolean expandioX = rangoXAlto.getUpperBound() > rangoXBajo.getUpperBound() + 2.0;
                    boolean expandioY1 = (rangoY1Alto.getUpperBound() >= 850.0)
                            && (rangoY1Alto.getUpperBound() > rangoY1Bajo.getUpperBound() * 10.0);
                    boolean expandioY2 = (rangoY2Alto.getUpperBound() >= 420.0)
                            && (rangoY2Alto.getUpperBound() > rangoY2Bajo.getUpperBound() * 10.0);
                    boolean expandioScat = (rangoScatAlto.getUpperBound() >= 420.0)
                            && (rangoScatAlto.getUpperBound() > rangoScatBajo.getUpperBound() * 10.0);

                    pasoCaso2 = expandioX && expandioY1 && expandioY2 && expandioScat;

                    log(String.format(Locale.US,
                            "  • Escala expandida (Gigabit/420 ms) -> X:[0..%.2f s] | Y1:[%.1f..%.1f Mbps] | Y2:[%.1f..%.1f ms] | Scatter Y:[%.1f..%.1f ms]",
                            rangoXAlto.getUpperBound(),
                            rangoY1Alto.getLowerBound(), rangoY1Alto.getUpperBound(),
                            rangoY2Alto.getLowerBound(), rangoY2Alto.getUpperBound(),
                            rangoScatAlto.getLowerBound(), rangoScatAlto.getUpperBound()));
                    log(String.format(
                            "  • Verificación autoescalado -> X=%s | Y1(Mbps)=%s | Y2(ms)=%s | Scatter(ms)=%s -> [%s]",
                            expandioX ? "OK" : "ERR", expandioY1 ? "OK" : "ERR",
                            expandioY2 ? "OK" : "ERR", expandioScat ? "OK" : "ERR",
                            pasoCaso2 ? "APROBADO" : "FALLIDO"));

                    pruebaEnCurso.set(false);
                    if (alTerminar != null) {
                        alTerminar.run();
                    } else {
                        configurarBotones(false);
                        mostrarVeredictoIndividual("Caso QA-2", pasoCaso2);
                    }
                }), 250, TimeUnit.MILLISECONDS);
            }), 450, TimeUnit.MILLISECONDS);
        });
    }

    // =========================================================================
    // CASO QA-3: VACIADO DE CURVAS, MARCADORES Y RECONTRACCIÓN ENTRE ENSAYOS
    // =========================================================================
    private void ejecutarCaso3VaciadoEntreEnsayos(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotones(true);

        SwingUtilities.invokeLater(() -> {
            lblVeredictoQA.setText("Caso QA-3 (3/4): Verificando vaciado limpio de curvas y recontracción de escalas...");
            lblVeredictoQA.setForeground(new Color(251, 191, 36));
            panelBajoPrueba.getPestanasVisualizacion().setSelectedIndex(1);
            log("\n[CASO QA-3] VACIADO LIMPIO DE CURVAS, MARCADORES Y RECONTRACCIÓN ENTRE ENSAYOS:");

            PanelGraficaTemporalDual g2d = panelBajoPrueba.getPanelGraficaTemporalDual();
            PanelDispersionLatencia scat = panelBajoPrueba.getPanelDispersionLatencia();

            // Si el caso se lanzó de forma individual sobre gráficas vacías, sembrar primero una corrida grande
            if (g2d.getTotalPuntosRegistrados() == 0) {
                g2d.registrarMuestraPing(0.0, 380.0, false, 380.0);
                g2d.registrarMuestraPing(0.2, 0.0, true, 380.0);
                g2d.marcarInicioFaseDescarga();
                g2d.registrarMuestraDescarga(0.2, 780.0);
                scat.registrarMuestraLatencia(1, 0.0, 380.0, false, 380.0, 0.0);
                scat.registrarMuestraLatencia(2, 0.2, 0.0, true, 380.0, 0.0);
            }

            int puntosAntes = g2d.getTotalPuntosRegistrados();
            int scatAntes = scat.getTotalMuestrasRegistradas();

            // 1. Disparar preparación de un ensayo completamente nuevo
            panelBajoPrueba.prepararNuevoEnsayo("qa-ensayo-limpio.local", 80, 10, 3000);

            XYPlot plot2d = g2d.getXYPlot();
            XYPlot plotScat = scat.getXYPlot();

            int ptsPostClear = g2d.getTotalPuntosRegistrados();
            int downPostClear = plot2d.getDataset(0).getItemCount(0);
            int upPostClear = plot2d.getDataset(0).getItemCount(1);
            int latPostClear = plot2d.getDataset(1).getItemCount(0);
            int scatPostClear = scat.getTotalMuestrasRegistradas();

            Collection<?> markers2d = plot2d.getDomainMarkers(Layer.FOREGROUND);
            Collection<?> markersScat = plotScat.getDomainMarkers(Layer.FOREGROUND);
            boolean sinMarcadoresResiduales = (markers2d == null || markers2d.isEmpty())
                    && (markersScat == null || markersScat.isEmpty());

            boolean vaciadoTotalOk = (ptsPostClear == 0) && (downPostClear == 0)
                    && (upPostClear == 0) && (latPostClear == 0)
                    && (scatPostClear == 0) && (scat.getConteoPerdidosActual() == 0)
                    && sinMarcadoresResiduales;

            log(String.format(
                    "  • Vaciado tras ensayo previo (antes: 2D=%d, Scatter=%d) -> post-clear: 2D=%d, Scatter=%d, Marcadores limpios=%s [%s]",
                    puntosAntes, scatAntes, ptsPostClear, scatPostClear,
                    sinMarcadoresResiduales, vaciadoTotalOk ? "OK" : "ERROR"));

            // 2. Cargar un segundo ensayo pequeño (10 PING ~12 ms, 15 DOWN ~24 Mbps, 15 UP ~9 Mbps)
            ejecutorInyeccion.schedule(() -> SwingUtilities.invokeLater(() -> {
                for (int i = 1; i <= 10; i++) {
                    double rtt = 11.5 + (i % 3) * 0.6;
                    g2d.registrarMuestraPing((i - 1) * 0.2, rtt, false, 12.1);
                    scat.registrarMuestraLatencia(i, (i - 1) * 0.2, rtt, false, 12.1, 0.5);
                }
                g2d.marcarInicioFaseDescarga();
                for (int i = 1; i <= 15; i++) {
                    g2d.registrarMuestraDescarga(i * 0.2, 22.0 + (i % 4) * 1.1);
                }
                g2d.marcarInicioFaseSubida();
                for (int i = 1; i <= 15; i++) {
                    g2d.registrarMuestraSubida(i * 0.2, 8.5 + (i % 3) * 0.6);
                }
                lblPuntosGraficados.setText("Puntos 2D: " + g2d.getTotalPuntosRegistrados());

                ejecutorInyeccion.schedule(() -> SwingUtilities.invokeLater(() -> {
                    Range y1Nuevo = plot2d.getRangeAxis(0).getRange();
                    Range y2Nuevo = plot2d.getRangeAxis(1).getRange();
                    int totalNuevo = g2d.getTotalPuntosRegistrados();
                    boolean escalasRecontraidas = (y1Nuevo.getUpperBound() < 80.0)
                            && (y2Nuevo.getUpperBound() < 50.0);
                    boolean sinResiduos = (totalNuevo == 40) && (scat.getTotalMuestrasRegistradas() == 10)
                            && (scat.getConteoPerdidosActual() == 0);

                    pasoCaso3 = vaciadoTotalOk && escalasRecontraidas && sinResiduos;

                    log(String.format(Locale.US,
                            "  • Nuevo ensayo pequeño -> Total 2D=%d (esperado 40) | Y1 Máx=%.1f Mbps (<80) | Y2 Máx=%.1f ms (<50) -> [%s]",
                            totalNuevo, y1Nuevo.getUpperBound(), y2Nuevo.getUpperBound(),
                            pasoCaso3 ? "APROBADO" : "FALLIDO"));

                    pruebaEnCurso.set(false);
                    if (alTerminar != null) {
                        alTerminar.run();
                    } else {
                        configurarBotones(false);
                        mostrarVeredictoIndividual("Caso QA-3", pasoCaso3);
                    }
                }), 250, TimeUnit.MILLISECONDS);
            }), 350, TimeUnit.MILLISECONDS);
        });
    }

    // =========================================================================
    // CASO QA-4: CONSISTENCIA DE DATOS ENTRE SCATTER PLOT Y DIAGRAMA RADAR QoS
    // =========================================================================
    private void ejecutarCaso4ConsistenciaDatosGraficos(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotones(true);

        SwingUtilities.invokeLater(() -> {
            lblVeredictoQA.setText("Caso QA-4 (4/4): Auditando consistencia de Scatter Plot y Diagrama Radar QoS...");
            lblVeredictoQA.setForeground(new Color(251, 191, 36));
            panelBajoPrueba.prepararNuevoEnsayo("qa-consistencia-sla.local", 443, 20, 4000);
            panelBajoPrueba.getPestanasVisualizacion().setSelectedIndex(2); // Pestaña 3: Scatter Plot
            log("\n[CASO QA-4] CONSISTENCIA DE DATOS GRÁFICOS (SCATTER PLOT + RADAR 4/5 EJES):");

            PanelDispersionLatencia scat = panelBajoPrueba.getPanelDispersionLatencia();
            PanelRadarQoS radar = panelBajoPrueba.getPanelRadarQoS();

            // Serie determinista de 20 paquetes: 16 en 20.0 ms, 2 picos en 210.0 ms, 2 perdidos (10% loss)
            double[] rttPatron = {
                20.0, 20.0, 20.0, 20.0, 210.0,
                20.0, 20.0, -1.0, 20.0, 20.0,
                20.0, 20.0, 210.0, 20.0, 20.0,
                -1.0, 20.0, 20.0, 20.0, 20.0
            };

            double suma = 0.0;
            double sumaJit = 0.0;
            double ant = -1.0;
            int rec = 0;

            for (int i = 0; i < rttPatron.length; i++) {
                boolean perdido = rttPatron[i] < 0;
                double rtt = perdido ? 0.0 : rttPatron[i];
                if (!perdido) {
                    suma += rtt;
                    rec++;
                    if (ant >= 0.0) {
                        sumaJit += Math.abs(rtt - ant);
                    }
                    ant = rtt;
                }
                double media = (rec > 0) ? (suma / rec) : 0.0;
                double jit = (rec > 1) ? (sumaJit / (rec - 1)) : 0.0;
                scat.registrarMuestraLatencia(i + 1, i * 0.2, rtt, perdido, media, jit);
            }

            // Capturar valores inmutables (final) antes de usarlos dentro de la lambda
            final double mediaFinal = (rec > 0) ? (suma / rec) : 0.0;
            final double jitFinal = (rec > 1) ? (sumaJit / (rec - 1)) : 0.0;

            XYDataset dsScat = scat.getXYPlot().getDataset();
            int nNormales = dsScat.getItemCount(0);
            int nPicos = dsScat.getItemCount(1);
            int nPerdidos = dsScat.getItemCount(2);
            int sumaSeries = nNormales + nPicos + nPerdidos;

            boolean scatterConsistente = (scat.getTotalMuestrasRegistradas() == 20)
                    && (sumaSeries == 20)
                    && (nPerdidos == 2 && scat.getConteoPerdidosActual() == 2)
                    && (nPicos >= 2 && scat.getConteoPicosActual() == nPicos);

            log(String.format(
                    "  • Scatter Plot -> Total=%d | Series (Estables=%d + Picos=%d + Perdidos=%d = %d) [%s]",
                    scat.getTotalMuestrasRegistradas(), nNormales, nPicos, nPerdidos, sumaSeries,
                    scatterConsistente ? "OK" : "ERROR"));

            // Cambiar a Pestaña 4 (Radar QoS) y verificar proyección + conmutación 4 <-> 5 ejes
            ejecutorInyeccion.schedule(() -> SwingUtilities.invokeLater(() -> {
                panelBajoPrueba.getPestanasVisualizacion().setSelectedIndex(3); // Pestaña 4: Radar
                ResultadoDiagnosticoQoS diag = clasificadorQoS.evaluarCalidadEnlace(
                        42.0, 16.0, mediaFinal, jitFinal, 10.0);

                radar.mostrarDiagnosticoFinal(diag);

                double esperadoThr = ((ClasificadorQoS.PESO_DESCARGA * diag.getPuntajeDescarga())
                        + (ClasificadorQoS.PESO_SUBIDA * diag.getPuntajeSubida()))
                        / (ClasificadorQoS.PESO_DESCARGA + ClasificadorQoS.PESO_SUBIDA);
                double calculadoThr = PanelRadarQoS.calcularPuntajeThroughputConsolidado(
                        diag.getPuntajeDescarga(), diag.getPuntajeSubida());
                boolean formulaThrOk = Math.abs(esperadoThr - calculadoThr) < 0.01;

                // Conmutar 4 ejes -> 5 ejes -> 4 ejes verificando estado limpio
                radar.setModoCincoEjes(true);
                boolean entro5 = radar.isModoCincoEjes();
                radar.setModoCincoEjes(false);
                boolean volvio4 = !radar.isModoCincoEjes();

                pasoCaso4 = scatterConsistente && formulaThrOk && entro5 && volvio4;

                log(String.format(Locale.US,
                        "  • Radar QoS -> Categoría=%s (%.1f/100) | Subíndice Thr=%.2f (esperado %.2f) | Conmutación 4/5 ejes=%s -> [%s]",
                        diag.getCalificacionTexto().toUpperCase(Locale.ROOT), diag.getIndiceGlobalQoS(),
                        calculadoThr, esperadoThr, (entro5 && volvio4) ? "OK" : "ERROR",
                        pasoCaso4 ? "APROBADO" : "FALLIDO"));

                pruebaEnCurso.set(false);
                if (alTerminar != null) {
                    alTerminar.run();
                } else {
                    configurarBotones(false);
                    mostrarVeredictoIndividual("Caso QA-4", pasoCaso4);
                }
            }), 650, TimeUnit.MILLISECONDS);
        });
    }

    private void publicarDictamenFinalSuite() {
        int aprobados = (pasoCaso1 ? 1 : 0) + (pasoCaso2 ? 1 : 0) + (pasoCaso3 ? 1 : 0) + (pasoCaso4 ? 1 : 0);
        boolean todosOk = (aprobados == 4);

        log("\n========================================================================================");
        log(String.format(
                " RESULTADO GLOBAL SUITE QA TAREA #30 (HU-06): %d/4 CASOS APROBADOS [%s]",
                aprobados, todosOk ? "LISTA PARA CIERRE DE HU-06 Y SPRINT 3" : "REVISAR FALLOS"));
        log("========================================================================================");

        lblVeredictoQA.setText(String.format("SUITE QA #30 COMPLETADA: %d/4 CASOS APROBADOS", aprobados));
        lblVeredictoQA.setForeground(todosOk ? new Color(85, 239, 196) : new Color(248, 113, 113));

        suiteEnCurso.set(false);
        pruebaEnCurso.set(false);
        configurarBotones(false);
    }

    private void mostrarVeredictoIndividual(String nombreCaso, boolean aprobado) {
        lblVeredictoQA.setText(nombreCaso + ": " + (aprobado ? "APROBADO" : "FALLIDO"));
        lblVeredictoQA.setForeground(aprobado ? new Color(85, 239, 196) : new Color(248, 113, 113));
    }

    private void detenerPruebaActiva() {
        suiteEnCurso.set(false);
        detenerSoloInyeccion();
        pruebaEnCurso.set(false);
        configurarBotones(false);
        lblVeredictoQA.setText("Ejecución QA detenida manualmente");
        lblVeredictoQA.setForeground(new Color(251, 191, 36));
        log("  [QA #30] Ejecución interrumpida manualmente sin bloqueo del EDT.");
    }

    private void detenerSoloInyeccion() {
        if (tareaInyeccionActiva != null && !tareaInyeccionActiva.isDone()) {
            tareaInyeccionActiva.cancel(true);
        }
    }

    private double obtenerEdtPromedioMs() {
        int n = watchdogMuestras.get();
        return (n <= 0) ? 0.0 : ((watchdogSumaMicros.get() / (double) n) / 1000.0);
    }

    private double obtenerEdtMaximoMs() {
        return watchdogMaxMicros.get() / 1000.0;
    }

    private void log(String linea) {
        System.out.println(linea);
        SwingUtilities.invokeLater(() -> panelBajoPrueba.agregarLineaBitacora(linea));
    }

    private void liberarRecursos() {
        suiteEnCurso.set(false);
        detenerSoloInyeccion();
        if (tareaWatchdogActiva != null) {
            tareaWatchdogActiva.cancel(true);
        }
        ejecutorInyeccion.shutdownNow();
        ejecutorWatchdog.shutdownNow();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            PruebasRendimientoGraficasHU06 bancoQA = new PruebasRendimientoGraficasHU06();
            bancoQA.setVisible(true);
        });
    }
}
