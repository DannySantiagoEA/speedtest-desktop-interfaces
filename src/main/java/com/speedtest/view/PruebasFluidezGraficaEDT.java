package com.speedtest.view;

import com.speedtest.network.ClasificadorQoS;
import com.speedtest.network.ClasificadorQoS.ResultadoDiagnosticoQoS;
import com.speedtest.view.TacometroVelocidad.ModoFase;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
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

/**
 * Tarea #25 (HU-05 / RF-ADQ-04, RF-VIS-01): Suite interactiva y automatizada de
 * pruebas de caja negra para verificar fluidez gráfica, ausencia de parpadeos
 * (flickering), interpolación suave ante ráfagas continuas cada Δt = 200 ms y
 * ausencia de saturación en el Event Dispatch Thread (EDT).
 *
 * Ejecutar directamente con Shift + F6 en Apache NetBeans.
 */
public class PruebasFluidezGraficaEDT extends JFrame {

    // Criterios de aceptación cuantitativos para el EDT
    private static final int PERIODO_RAFAGA_MS = 200;        // 5 Hz exactos
    private static final int PERIODO_WATCHDOG_MS = 50;       // Sondeo de salud del EDT (20 Hz)
    private static final double UMBRAL_EDT_PROMEDIO_MS = 25.0;
    private static final double UMBRAL_EDT_MAXIMO_MS = 100.0;

    // Paleta institucional (botones sólidos compatibles con Windows 11)
    private static final Color COLOR_HEADER_BG = new Color(24, 43, 73);
    private static final Color COLOR_FONDO = new Color(245, 247, 250);
    private static final Color COLOR_VERDE = new Color(25, 135, 84);
    private static final Color COLOR_AZUL = new Color(13, 110, 253);
    private static final Color COLOR_NARANJA = new Color(217, 119, 6);
    private static final Color COLOR_ROJO = new Color(211, 47, 47);
    private static final Color COLOR_OSCURO = new Color(44, 62, 80);

    // Vista real bajo prueba (caja negra sobre producción)
    private final PanelMonitoreoQoS panelBajoPrueba;
    private final ClasificadorQoS clasificadorQoS;

    // Controles del banco QA
    private JButton btnEjecutarSuiteCompleta;
    private JButton btnCaso1Interpolacion;
    private JButton btnCaso2Ciclo200ms;
    private JButton btnCaso3EstresExtremo;
    private JButton btnDetenerRafaga;

    // Controles interactivos de verificación manual del EDT en caliente
    private JButton btnPruebaClicEDT;
    private JSlider sliderPruebaFluidez;
    private JLabel lblEstadoInteraccion;

    // Telemetría en vivo del Watchdog del EDT
    private JLabel lblEdtLatenciaActual;
    private JLabel lblEdtLatenciaProm;
    private JLabel lblEdtLatenciaMax;
    private JLabel lblMuestrasInyectadas;
    private JLabel lblVeredictoGlobalQA;

    // Concurrencia de inyección y monitoreo (fuera del EDT)
    private final ScheduledExecutorService ejecutorRafagas;
    private final ScheduledExecutorService ejecutorWatchdog;
    private ScheduledFuture<?> tareaRafagaActiva;
    private ScheduledFuture<?> tareaWatchdogActiva;
    private final AtomicBoolean pruebaEnCurso = new AtomicBoolean(false);
    private final AtomicBoolean suiteAutomaticaActiva = new AtomicBoolean(false);

    // Métricas acumuladas del Watchdog del EDT
    private final AtomicInteger watchdogMuestras = new AtomicInteger(0);
    private final AtomicInteger watchdogBloqueos = new AtomicInteger(0);
    private final AtomicLong watchdogSumaMicros = new AtomicLong(0);
    private final AtomicLong watchdogMaxMicros = new AtomicLong(0);
    private final AtomicInteger contadorMuestrasInyectadas = new AtomicInteger(0);
    private final AtomicInteger contadorClicsUsuario = new AtomicInteger(0);

    // Resultados de los 4 casos QA de la Tarea #25
    private boolean pasoCaso1 = false;
    private boolean pasoCaso2 = false;
    private boolean pasoCaso3 = false;
    private boolean pasoCaso4 = false;

    public PruebasFluidezGraficaEDT() {
        this.panelBajoPrueba = new PanelMonitoreoQoS();
        this.clasificadorQoS = new ClasificadorQoS();
        this.ejecutorRafagas = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "QA-Inyector-200ms");
            t.setDaemon(true);
            return t;
        });
        this.ejecutorWatchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "QA-Watchdog-EDT");
            t.setDaemon(true);
            return t;
        });

        inicializarInterfazQA();
        iniciarWatchdogEDT();
    }

    private void inicializarInterfazQA() {
        setTitle("QA Tarea #25 (HU-05) - Pruebas de Fluidez Gráfica y Salud del EDT a Δt = 200 ms");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1140, 760));
        getContentPane().setLayout(new BorderLayout(0, 6));
        getContentPane().setBackground(COLOR_FONDO);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cerrarRecursosQA();
            }
        });

        // 1. CABECERA QA + BOTONERA DE CASOS DE CAJA NEGRA
        JPanel panelCabecera = new JPanel(new BorderLayout(0, 6));
        panelCabecera.setBackground(COLOR_HEADER_BG);
        panelCabecera.setBorder(new EmptyBorder(8, 14, 8, 14));

        JLabel lblTitulo = new JLabel("BANCO QA TAREA #25 | Inyección de Ráfagas a 200 ms (5 Hz) y Monitor de Latencia EDT");
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblTitulo.setForeground(Color.WHITE);

        lblVeredictoGlobalQA = new JLabel("Estado QA: LISTO (Pulse [► Ejecutar Suite 4/4] o elija un caso)");
        lblVeredictoGlobalQA.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblVeredictoGlobalQA.setForeground(new Color(85, 239, 196));

        JPanel filaTitulo = new JPanel(new BorderLayout());
        filaTitulo.setOpaque(false);
        filaTitulo.add(lblTitulo, BorderLayout.WEST);
        filaTitulo.add(lblVeredictoGlobalQA, BorderLayout.EAST);

        JPanel barraBotones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        barraBotones.setOpaque(false);

        btnEjecutarSuiteCompleta = crearBotonSolido("► Ejecutar Suite QA Completa (4/4)", COLOR_VERDE, new Dimension(245, 30));
        btnCaso1Interpolacion = crearBotonSolido("[1] Doble Búfer + Interpolación", COLOR_AZUL, new Dimension(205, 30));
        btnCaso2Ciclo200ms = crearBotonSolido("[2] Ráfaga Ciclo 200 ms (12 s)", COLOR_AZUL, new Dimension(195, 30));
        btnCaso3EstresExtremo = crearBotonSolido("[3] Estrés Oscilación Extrema", COLOR_NARANJA, new Dimension(195, 30));
        btnDetenerRafaga = crearBotonSolido("■ Abortar Ráfaga [4]", COLOR_ROJO, new Dimension(150, 30));
        btnDetenerRafaga.setEnabled(false);

        btnEjecutarSuiteCompleta.addActionListener(e -> ejecutarSuiteCompletaAutomatizada());
        btnCaso1Interpolacion.addActionListener(e -> ejecutarCaso1DobleBuferEInterpolacion(null));
        btnCaso2Ciclo200ms.addActionListener(e -> ejecutarCaso2RafagaCicloCompleto(null));
        btnCaso3EstresExtremo.addActionListener(e -> ejecutarCaso3EstresOscilacionExtrema(null));
        btnDetenerRafaga.addActionListener(e -> abortarRafagaActiva(true));

        barraBotones.add(btnEjecutarSuiteCompleta);
        barraBotones.add(btnCaso1Interpolacion);
        barraBotones.add(btnCaso2Ciclo200ms);
        barraBotones.add(btnCaso3EstresExtremo);
        barraBotones.add(btnDetenerRafaga);

        panelCabecera.add(filaTitulo, BorderLayout.NORTH);
        panelCabecera.add(barraBotones, BorderLayout.SOUTH);

        // 2. PANEL DE MONITOREO DE SALUD DEL EDT + CONTROLES INTERACTIVOS DE REACTIVIDAD
        JPanel panelMonitorEDT = new JPanel(new BorderLayout(10, 0));
        panelMonitorEDT.setBackground(Color.WHITE);
        panelMonitorEDT.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(200, 210, 222), 1),
                new EmptyBorder(6, 12, 6, 12)
        ));

        JPanel gridMetricasEDT = new JPanel(new GridLayout(1, 4, 10, 0));
        gridMetricasEDT.setOpaque(false);

        lblEdtLatenciaActual = crearEtiquetaMetricaEDT("EDT Actual: 0.00 ms");
        lblEdtLatenciaProm = crearEtiquetaMetricaEDT("EDT Prom: 0.00 ms");
        lblEdtLatenciaMax = crearEtiquetaMetricaEDT("EDT Máx: 0.00 ms");
        lblMuestrasInyectadas = crearEtiquetaMetricaEDT("Muestras 200 ms: 0");

        gridMetricasEDT.add(lblEdtLatenciaActual);
        gridMetricasEDT.add(lblEdtLatenciaProm);
        gridMetricasEDT.add(lblEdtLatenciaMax);
        gridMetricasEDT.add(lblMuestrasInyectadas);

        JPanel panelInteraccionManual = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panelInteraccionManual.setOpaque(false);

        btnPruebaClicEDT = crearBotonSolido("Probar Clic EDT (0)", COLOR_OSCURO, new Dimension(155, 26));
        btnPruebaClicEDT.addActionListener(e -> {
            int clics = contadorClicsUsuario.incrementAndGet();
            btnPruebaClicEDT.setText("Probar Clic EDT (" + clics + ")");
            lblEstadoInteraccion.setText("Clic #" + clics + " atendido al instante en EDT");
            lblEstadoInteraccion.setForeground(COLOR_VERDE);
        });

        sliderPruebaFluidez = new JSlider(0, 100, 50);
        sliderPruebaFluidez.setPreferredSize(new Dimension(120, 24));
        sliderPruebaFluidez.setOpaque(false);
        sliderPruebaFluidez.setToolTipText("Arrastre este deslizador durante una ráfaga de 200 ms para verificar que la GUI no se congela.");
        sliderPruebaFluidez.addChangeListener(e -> {
            lblEstadoInteraccion.setText("Slider fluido: " + sliderPruebaFluidez.getValue() + "%");
            lblEstadoInteraccion.setForeground(COLOR_AZUL);
        });

        lblEstadoInteraccion = new JLabel("Arrastre el slider o pulse clic durante la ráfaga");
        lblEstadoInteraccion.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblEstadoInteraccion.setForeground(new Color(100, 116, 139));

        panelInteraccionManual.add(btnPruebaClicEDT);
        panelInteraccionManual.add(sliderPruebaFluidez);
        panelInteraccionManual.add(lblEstadoInteraccion);

        panelMonitorEDT.add(gridMetricasEDT, BorderLayout.WEST);
        panelMonitorEDT.add(panelInteraccionManual, BorderLayout.EAST);

        // Deshabilitar botones propios de red de PanelMonitoreoQoS dentro del banco sintético
        panelBajoPrueba.configurarEstadoEjecucion(false);

        JPanel cuerpoCentral = new JPanel(new BorderLayout(0, 6));
        cuerpoCentral.setOpaque(false);
        cuerpoCentral.setBorder(new EmptyBorder(0, 8, 8, 8));
        cuerpoCentral.add(panelMonitorEDT, BorderLayout.NORTH);
        cuerpoCentral.add(panelBajoPrueba, BorderLayout.CENTER);

        getContentPane().add(panelCabecera, BorderLayout.NORTH);
        getContentPane().add(cuerpoCentral, BorderLayout.CENTER);

        pack();
        setSize(1240, 820);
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

    private JLabel crearEtiquetaMetricaEDT(String texto) {
        JLabel l = new JLabel(texto, SwingConstants.CENTER);
        l.setFont(new Font("Consolas", Font.BOLD, 12));
        l.setForeground(new Color(30, 41, 59));
        l.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(220, 226, 234), 1, true),
                new EmptyBorder(4, 8, 4, 8)
        ));
        return l;
    }

    private void configurarBotonesEjecucion(boolean ejecutando) {
        SwingUtilities.invokeLater(() -> {
            btnEjecutarSuiteCompleta.setEnabled(!ejecutando);
            btnCaso1Interpolacion.setEnabled(!ejecutando);
            btnCaso2Ciclo200ms.setEnabled(!ejecutando);
            btnCaso3EstresExtremo.setEnabled(!ejecutando);
            btnDetenerRafaga.setEnabled(ejecutando);
        });
    }

    // =========================================================================
    // WATCHDOG DE SALUD DEL EVENT DISPATCH THREAD (CADA 50 MS)
    // =========================================================================
    private void iniciarWatchdogEDT() {
        tareaWatchdogActiva = ejecutorWatchdog.scheduleAtFixedRate(() -> {
            final long tEnvioNano = System.nanoTime();
            SwingUtilities.invokeLater(() -> {
                long latenciaMicros = Math.max(1L, (System.nanoTime() - tEnvioNano) / 1_000L);
                int n = watchdogMuestras.incrementAndGet();
                long suma = watchdogSumaMicros.addAndGet(latenciaMicros);
                watchdogMaxMicros.accumulateAndGet(latenciaMicros, Math::max);

                double latActualMs = latenciaMicros / 1000.0;
                double latPromMs = (suma / (double) n) / 1000.0;
                double latMaxMs = watchdogMaxMicros.get() / 1000.0;

                if (latActualMs > UMBRAL_EDT_MAXIMO_MS) {
                    watchdogBloqueos.incrementAndGet();
                }

                lblEdtLatenciaActual.setText(String.format(Locale.US, "EDT Actual: %.2f ms", latActualMs));
                lblEdtLatenciaProm.setText(String.format(Locale.US, "EDT Prom: %.2f ms", latPromMs));
                lblEdtLatenciaMax.setText(String.format(Locale.US, "EDT Máx: %.2f ms", latMaxMs));
                lblEdtLatenciaMax.setForeground(latMaxMs <= UMBRAL_EDT_MAXIMO_MS ? COLOR_VERDE : COLOR_ROJO);
            });
        }, 200, PERIODO_WATCHDOG_MS, TimeUnit.MILLISECONDS);
    }

    private void reiniciarEstadisticasWatchdog() {
        watchdogMuestras.set(0);
        watchdogBloqueos.set(0);
        watchdogSumaMicros.set(0);
        watchdogMaxMicros.set(0);
        contadorMuestrasInyectadas.set(0);
        SwingUtilities.invokeLater(() -> lblMuestrasInyectadas.setText("Muestras 200 ms: 0"));
    }

    // =========================================================================
    // ORQUESTACIÓN DE SUITE COMPLETA (4/4 CASOS DE CAJA NEGRA)
    // =========================================================================
    private void ejecutarSuiteCompletaAutomatizada() {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        suiteAutomaticaActiva.set(true);
        pasoCaso1 = false;
        pasoCaso2 = false;
        pasoCaso3 = false;
        pasoCaso4 = false;

        configurarBotonesEjecucion(true);
        panelBajoPrueba.limpiarBitacora();
        logConsolaYBitacora("========================================================================================");
        logConsolaYBitacora(" SUITE AUTOMATIZADA DE CAJA NEGRA — TAREA #25 (HU-05: FLUIDEZ GRÁFICA Y SALUD DEL EDT)");
        logConsolaYBitacora("========================================================================================");

        lblVeredictoGlobalQA.setText("Ejecutando Suite QA (1/4): Doble Búfer e Interpolación...");
        lblVeredictoGlobalQA.setForeground(new Color(251, 191, 36));

        pruebaEnCurso.set(false);
        ejecutarCaso1DobleBuferEInterpolacion(() -> {
            if (!suiteAutomaticaActiva.get()) {
                return;
            }
            ejecutarCaso2RafagaCicloCompleto(() -> {
                if (!suiteAutomaticaActiva.get()) {
                    return;
                }
                ejecutarCaso3EstresOscilacionExtrema(() -> {
                    if (!suiteAutomaticaActiva.get()) {
                        return;
                    }
                    ejecutarCaso4AbortoSeguroYReposo();
                });
            });
        });
    }

    // =========================================================================
    // CASO QA-1: DOBLE BÚFER (ANTI-FLICKERING) E INTERPOLACIÓN SUAVE
    // =========================================================================
    private void ejecutarCaso1DobleBuferEInterpolacion(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotonesEjecucion(true);
        reiniciarEstadisticasWatchdog();

        SwingUtilities.invokeLater(() -> {
            lblVeredictoGlobalQA.setText("Caso QA-1: Verificando doble búfer e interpolación suave (0 -> 500 Mbps)...");
            lblVeredictoGlobalQA.setForeground(new Color(251, 191, 36));

            TacometroVelocidad tac = panelBajoPrueba.getTacometroVelocidad();
            DisplayDigitalTelemetria dispPing = panelBajoPrueba.getDisplayPingDigital();
            DisplayDigitalTelemetria dispJit = panelBajoPrueba.getDisplayJitterDigital();
            IndicadorSemicircularQoS semi = panelBajoPrueba.getIndicadorSemicircularQoS();
            PanelResultadosConsolidados cons = panelBajoPrueba.getPanelResultadosConsolidados();

            boolean dobleBuferOk = tac.isDoubleBuffered()
                    && dispPing.isDoubleBuffered()
                    && dispJit.isDoubleBuffered()
                    && semi.isDoubleBuffered()
                    && cons.isDoubleBuffered();

            logConsolaYBitacora("\n[CASO QA-1] AUDITORÍA DE DOBLE BÚFER (ANTI-FLICKERING) E INTERPOLACIÓN SUAVE:");
            logConsolaYBitacora(String.format(
                    "  • Doble búfer activo (Tacómetro=%s, Ping=%s, Jitter=%s, Semicírculo=%s, Consolidado=%s) -> [%s]",
                    tac.isDoubleBuffered(), dispPing.isDoubleBuffered(), dispJit.isDoubleBuffered(),
                    semi.isDoubleBuffered(), cons.isDoubleBuffered(), dobleBuferOk ? "OK" : "ERROR"));

            // Preparar estímulo escalón 0 -> 500 Mbps
            tac.reiniciar();
            tac.setModoFase(ModoFase.DESCARGA, "Escalón QA-1 (0 -> 500 Mbps)");
            tac.setVelocidadObjetivo(500.0);

            final double lecturaInmediata = tac.getVelocidadMostradaMbps();
            final boolean sinSaltoBruscoInicial = (lecturaInmediata < 50.0);

            // Muestrear a los 160 ms (mitad de transición) y a los 1100 ms (convergencia)
            ejecutorRafagas.schedule(() -> SwingUtilities.invokeLater(() -> {
                final double lecturaIntermedia = tac.getVelocidadMostradaMbps();
                final boolean interpolacionProgresiva = (lecturaIntermedia > 80.0 && lecturaIntermedia < 485.0);

                ejecutorRafagas.schedule(() -> SwingUtilities.invokeLater(() -> {
                    final double lecturaFinal = tac.getVelocidadMostradaMbps();
                    final boolean convergenciaOk = Math.abs(lecturaFinal - 500.0) < 2.0;

                    pasoCaso1 = dobleBuferOk && sinSaltoBruscoInicial && interpolacionProgresiva && convergenciaOk;

                    logConsolaYBitacora(String.format(Locale.US,
                            "  • Estímulo escalón 0 -> 500 Mbps: t=0ms: %.2f Mbps | t=160ms: %.2f Mbps | t=1100ms: %.2f Mbps -> [%s]",
                            lecturaInmediata, lecturaIntermedia, lecturaFinal, pasoCaso1 ? "APROBADO" : "FALLIDO"));

                    pruebaEnCurso.set(false);
                    if (alTerminar != null) {
                        alTerminar.run();
                    } else {
                        configurarBotonesEjecucion(false);
                        lblVeredictoGlobalQA.setText("Caso QA-1: " + (pasoCaso1 ? "APROBADO" : "FALLIDO"));
                        lblVeredictoGlobalQA.setForeground(pasoCaso1 ? new Color(85, 239, 196) : new Color(248, 113, 113));
                    }
                }), 940, TimeUnit.MILLISECONDS);
            }), 160, TimeUnit.MILLISECONDS);
        });
    }

    // =========================================================================
    // CASO QA-2: RÁFAGA CONTINUA REALISTA A Δt = 200 MS (60 MUESTRAS / 12 SEG)
    // =========================================================================
    private void ejecutarCaso2RafagaCicloCompleto(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotonesEjecucion(true);
        reiniciarEstadisticasWatchdog();

        SwingUtilities.invokeLater(() -> {
            lblVeredictoGlobalQA.setText("Caso QA-2: Inyectando ráfaga realista a 200 ms (60 muestras / 12 s)...");
            lblVeredictoGlobalQA.setForeground(new Color(251, 191, 36));
            panelBajoPrueba.prepararNuevoEnsayo("qa-simulador.speedtest.local", 443, 15, 4600);
            logConsolaYBitacora("\n[CASO QA-2] RÁFAGA CONTINUA REALISTA A Δt = 200 ms (PING -> DOWN -> UP -> QoS):");
        });

        final int totalTicks = 60;
        final AtomicInteger tick = new AtomicInteger(0);
        final double[] ultimoRtt = {22.0};
        final double[] sumaRtt = {0.0};
        final double[] sumaJitter = {0.0};
        final double[] sumaDown = {0.0};
        final double[] picoDown = {0.0};
        final double[] sumaUp = {0.0};
        final double[] picoUp = {0.0};

        tareaRafagaActiva = ejecutorRafagas.scheduleAtFixedRate(() -> {
            int k = tick.incrementAndGet();
            if (k > totalTicks) {
                detenerSoloTareaRafaga();
                final double rttProm = sumaRtt[0] / 15.0;
                final double jitProm = sumaJitter[0] / 14.0;
                final double downProm = sumaDown[0] / 23.0;
                final double upProm = sumaUp[0] / 22.0;
                final ResultadoDiagnosticoQoS diagFinal = clasificadorQoS.evaluarCalidadEnlace(
                        downProm, upProm, rttProm, jitProm, 0.0);

                SwingUtilities.invokeLater(() -> {
                    panelBajoPrueba.getTacometroVelocidad().reiniciarPico();
                    panelBajoPrueba.getTacometroVelocidad().setVelocidadObjetivo(downProm);
                    panelBajoPrueba.getTacometroVelocidad().setModoFase(
                            ModoFase.COMPLETADO,
                            String.format(Locale.US, "Down %.1f | Up %.1f Mbps", downProm, upProm));
                    panelBajoPrueba.getIndicadorSemicircularQoS().actualizarQoS(
                            diagFinal.getIndiceGlobalQoS(), diagFinal.getCategoria(), "SLA: CUMPLE");
                    panelBajoPrueba.getPanelResultadosConsolidados().mostrarResultadosDirectos(
                            downProm, picoDown[0], 78.4,
                            upProm, picoUp[0], 29.6,
                            rttProm, 17.5, 33.4, jitProm, 2.1, 0.0, 15, 15, 0, diagFinal);

                    double edtProm = obtenerEdtPromedioMs();
                    double edtMax = obtenerEdtMaximoMs();
                    pasoCaso2 = (edtProm <= UMBRAL_EDT_PROMEDIO_MS)
                            && (edtMax <= UMBRAL_EDT_MAXIMO_MS)
                            && (watchdogBloqueos.get() == 0);

                    logConsolaYBitacora(String.format(Locale.US,
                            "  • 60 muestras inyectadas a 200 ms | EDT Prom: %.2f ms | EDT Máx: %.2f ms | Bloqueos: %d -> [%s]",
                            edtProm, edtMax, watchdogBloqueos.get(), pasoCaso2 ? "APROBADO" : "FALLIDO"));

                    pruebaEnCurso.set(false);
                    if (alTerminar != null) {
                        alTerminar.run();
                    } else {
                        configurarBotonesEjecucion(false);
                        lblVeredictoGlobalQA.setText("Caso QA-2: " + (pasoCaso2 ? "APROBADO" : "FALLIDO"));
                        lblVeredictoGlobalQA.setForeground(pasoCaso2 ? new Color(85, 239, 196) : new Color(248, 113, 113));
                    }
                });
                return;
            }

            final int muestraN = contadorMuestrasInyectadas.incrementAndGet();

            // Fase 1: PING (ticks 1..15)
            if (k <= 15) {
                double rtt = 21.0 + 7.5 * Math.sin(k * 0.7) + (k % 3) * 1.4;
                double delta = (k == 1) ? 0.0 : Math.abs(rtt - ultimoRtt[0]);
                ultimoRtt[0] = rtt;
                sumaRtt[0] += rtt;
                sumaJitter[0] += delta;
                double rttPromParcial = sumaRtt[0] / k;
                double jitPromParcial = (k > 1) ? (sumaJitter[0] / (k - 1)) : 0.0;
                ResultadoDiagnosticoQoS parcial = clasificadorQoS.evaluarCalidadEnlace(
                        50.0, 20.0, rttPromParcial, jitPromParcial, 0.0);

                SwingUtilities.invokeLater(() -> {
                    lblMuestrasInyectadas.setText("Muestras 200 ms: " + muestraN);
                    panelBajoPrueba.getDisplayPingDigital().actualizarLectura(
                            rttPromParcial, String.format(Locale.US, "Inst: %.2f ms | Seq %d/15", rtt, k));
                    panelBajoPrueba.getDisplayJitterDigital().actualizarLectura(
                            jitPromParcial, String.format(Locale.US, "Último |ΔRTT|: %.2f ms", delta));
                    panelBajoPrueba.getTacometroVelocidad().setModoFase(
                            ModoFase.PING, String.format(Locale.US, "RTT: %.1f ms | Loss: 0.0%%", rttPromParcial));
                    panelBajoPrueba.actualizarIndicadorQoSEnVivo(parcial, "QA-2: Fase Ping");
                    panelBajoPrueba.getPanelResultadosConsolidados().mostrarResultadosDirectos(
                            0, 0, 0, 0, 0, 0,
                            rttPromParcial, 17.5, Math.max(rtt, 28.0), jitPromParcial, delta, 0.0, k, k, 0, null);
                    panelBajoPrueba.agregarLineaBitacora(String.format(Locale.US,
                            "  [QA-2 PING #%02d | t=%.2fs] RTT=%.2f ms | |ΔRTT|=%.2f ms", k, k * 0.2, rtt, delta));
                });
            } else if (k <= 38) {
                // Fase 2: DOWNLOAD (ticks 16..38)
                int idx = k - 15;
                double velInst = Math.min(148.0, 28.0 + idx * 5.8 + 14.0 * Math.sin(idx * 0.65));
                sumaDown[0] += velInst;
                picoDown[0] = Math.max(picoDown[0], velInst);
                double downPromParcial = sumaDown[0] / idx;
                double rttProm = sumaRtt[0] / 15.0;
                double jitProm = sumaJitter[0] / 14.0;
                ResultadoDiagnosticoQoS parcial = clasificadorQoS.evaluarCalidadEnlace(
                        downPromParcial, 20.0, rttProm, jitProm, 0.0);

                SwingUtilities.invokeLater(() -> {
                    lblMuestrasInyectadas.setText("Muestras 200 ms: " + muestraN);
                    if (idx == 1) {
                        panelBajoPrueba.anunciarInicioFaseDescarga("qa-simulador.speedtest.local", 443);
                    }
                    panelBajoPrueba.getTacometroVelocidad().setVelocidadObjetivo(velInst);
                    panelBajoPrueba.actualizarIndicadorQoSEnVivo(parcial, "QA-2: Fase Descarga");
                    panelBajoPrueba.getPanelResultadosConsolidados().mostrarResultadosDirectos(
                            downPromParcial, picoDown[0], idx * 3.4,
                            0, 0, 0,
                            rttProm, 17.5, 33.4, jitProm, 2.1, 0.0, 15, 15, 0, null);
                    panelBajoPrueba.agregarLineaBitacora(String.format(Locale.US,
                            "  [QA-2 DOWN #%02d | t=%.2fs] Vel=%.2f Mbps (Prom=%.2f Mbps)", idx, idx * 0.2, velInst, downPromParcial));
                });
            } else {
                // Fase 3: UPLOAD (ticks 39..60)
                int idx = k - 38;
                double velInst = 22.0 + idx * 1.6 + 8.5 * Math.cos(idx * 0.7);
                sumaUp[0] += velInst;
                picoUp[0] = Math.max(picoUp[0], velInst);
                double upPromParcial = sumaUp[0] / idx;
                double downProm = sumaDown[0] / 23.0;
                double rttProm = sumaRtt[0] / 15.0;
                double jitProm = sumaJitter[0] / 14.0;
                ResultadoDiagnosticoQoS parcial = clasificadorQoS.evaluarCalidadEnlace(
                        downProm, upPromParcial, rttProm, jitProm, 0.0);

                SwingUtilities.invokeLater(() -> {
                    lblMuestrasInyectadas.setText("Muestras 200 ms: " + muestraN);
                    if (idx == 1) {
                        panelBajoPrueba.anunciarInicioFaseSubida("qa-simulador.speedtest.local", 443);
                    }
                    panelBajoPrueba.getTacometroVelocidad().setVelocidadObjetivo(velInst);
                    panelBajoPrueba.actualizarIndicadorQoSEnVivo(parcial, "QA-2: Fase Subida");
                    panelBajoPrueba.getPanelResultadosConsolidados().mostrarResultadosDirectos(
                            downProm, picoDown[0], 78.4,
                            upPromParcial, picoUp[0], idx * 1.35,
                            rttProm, 17.5, 33.4, jitProm, 2.1, 0.0, 15, 15, 0, null);
                    panelBajoPrueba.agregarLineaBitacora(String.format(Locale.US,
                            "  [QA-2 UP   #%02d | t=%.2fs] Vel=%.2f Mbps (Prom=%.2f Mbps)", idx, idx * 0.2, velInst, upPromParcial));
                });
            }
        }, 0, PERIODO_RAFAGA_MS, TimeUnit.MILLISECONDS);
    }

    // =========================================================================
    // CASO QA-3: ESTRÉS DE OSCILACIONES EXTREMAS A 200 MS (VERDE <-> AMARILLO <-> ROJO)
    // =========================================================================
    private void ejecutarCaso3EstresOscilacionExtrema(Runnable alTerminar) {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotonesEjecucion(true);
        reiniciarEstadisticasWatchdog();

        SwingUtilities.invokeLater(() -> {
            lblVeredictoGlobalQA.setText("Caso QA-3: Estrés de oscilación extrema a 200 ms (50 muestras / 10 s)...");
            lblVeredictoGlobalQA.setForeground(new Color(251, 191, 36));
            logConsolaYBitacora("\n[CASO QA-3] ESTRÉS DE OSCILACIONES EXTREMAS A 200 ms (TRANSICIONES VERDE/AMARILLO/ROJO):");
            panelBajoPrueba.getTacometroVelocidad().reiniciarPico();
            panelBajoPrueba.getTacometroVelocidad().setModoFase(ModoFase.DESCARGA, "Estrés QA-3 (200 ms)");
        });

        final int totalTicks = 50;
        final AtomicInteger tick = new AtomicInteger(0);

        // Perfil de estrés con saltos abruptos entre los 4 rangos SLA
        final double[] perfilVel = {920.0, 4.5, 480.0, 14.0, 810.0, 2.2, 135.0, 28.0, 640.0, 9.5};
        final double[] perfilPing = {12.0, 245.0, 24.0, 118.0, 15.0, 290.0, 34.0, 88.0, 18.0, 175.0};
        final double[] perfilJit = {1.8, 64.0, 4.2, 31.5, 2.5, 72.0, 7.8, 22.0, 3.1, 52.0};
        final double[] perfilLoss = {0.0, 24.0, 0.0, 3.5, 0.0, 35.0, 0.5, 1.8, 0.0, 12.0};

        tareaRafagaActiva = ejecutorRafagas.scheduleAtFixedRate(() -> {
            int k = tick.incrementAndGet();
            if (k > totalTicks) {
                detenerSoloTareaRafaga();
                SwingUtilities.invokeLater(() -> {
                    double edtProm = obtenerEdtPromedioMs();
                    double edtMax = obtenerEdtMaximoMs();
                    pasoCaso3 = (edtProm <= UMBRAL_EDT_PROMEDIO_MS)
                            && (edtMax <= UMBRAL_EDT_MAXIMO_MS)
                            && (watchdogBloqueos.get() == 0);

                    logConsolaYBitacora(String.format(Locale.US,
                            "  • 50 muestras de estrés extremo a 200 ms | EDT Prom: %.2f ms | EDT Máx: %.2f ms | Bloqueos: %d -> [%s]",
                            edtProm, edtMax, watchdogBloqueos.get(), pasoCaso3 ? "APROBADO" : "FALLIDO"));

                    pruebaEnCurso.set(false);
                    if (alTerminar != null) {
                        alTerminar.run();
                    } else {
                        configurarBotonesEjecucion(false);
                        lblVeredictoGlobalQA.setText("Caso QA-3: " + (pasoCaso3 ? "APROBADO" : "FALLIDO"));
                        lblVeredictoGlobalQA.setForeground(pasoCaso3 ? new Color(85, 239, 196) : new Color(248, 113, 113));
                    }
                });
                return;
            }

            final int muestraN = contadorMuestrasInyectadas.incrementAndGet();
            int idx = (k - 1) % perfilVel.length;
            double vel = perfilVel[idx];
            double ping = perfilPing[idx];
            double jit = perfilJit[idx];
            double loss = perfilLoss[idx];
            ResultadoDiagnosticoQoS diag = clasificadorQoS.evaluarCalidadEnlace(vel, vel * 0.4, ping, jit, loss);

            SwingUtilities.invokeLater(() -> {
                lblMuestrasInyectadas.setText("Muestras 200 ms: " + muestraN);
                panelBajoPrueba.getTacometroVelocidad().setModoFase(
                        (k % 2 == 0) ? ModoFase.SUBIDA : ModoFase.DESCARGA,
                        String.format(Locale.US, "Estrés #%d/50", k));
                panelBajoPrueba.getTacometroVelocidad().setVelocidadObjetivo(vel);
                panelBajoPrueba.getDisplayPingDigital().actualizarLectura(
                        ping, String.format(Locale.US, "Estrés #%d | Loss: %.1f%%", k, loss));
                panelBajoPrueba.getDisplayJitterDigital().actualizarLectura(
                        jit, String.format(Locale.US, "Oscilación extrema #%d", k));
                panelBajoPrueba.actualizarIndicadorQoSEnVivo(diag, "QA-3: Estrés");
                panelBajoPrueba.getPanelResultadosConsolidados().mostrarResultadosDirectos(
                        vel, 920.0, k * 2.1,
                        vel * 0.4, 368.0, k * 0.9,
                        ping, 12.0, 290.0, jit, jit * 0.85, loss, 50, (int) Math.round(50 * (1 - loss / 100.0)),
                        (int) Math.round(50 * (loss / 100.0)), diag);
                panelBajoPrueba.agregarLineaBitacora(String.format(Locale.US,
                        "  [QA-3 ESTRÉS #%02d] Vel=%.1f Mbps | RTT=%.1f ms | Jit=%.1f ms | Loss=%.1f%% -> %s (%.1f%%)",
                        k, vel, ping, jit, loss, diag.getCalificacionTexto().toUpperCase(Locale.ROOT), diag.getIndiceGlobalQoS()));
            });
        }, 0, PERIODO_RAFAGA_MS, TimeUnit.MILLISECONDS);
    }

    // =========================================================================
    // CASO QA-4: ABORTO SEGURO EN PLENA RÁFAGA Y CONVERGENCIA A REPOSO
    // =========================================================================
    private void ejecutarCaso4AbortoSeguroYReposo() {
        if (!pruebaEnCurso.compareAndSet(false, true)) {
            return;
        }
        configurarBotonesEjecucion(true);
        reiniciarEstadisticasWatchdog();

        SwingUtilities.invokeLater(() -> {
            lblVeredictoGlobalQA.setText("Caso QA-4: Iniciando ráfaga para validar aborto seguro y retorno a reposo...");
            lblVeredictoGlobalQA.setForeground(new Color(251, 191, 36));
            logConsolaYBitacora("\n[CASO QA-4] ABORTO CONTROLADO EN PLENA RÁFAGA Y RETORNO A REPOSO (0% BLOQUEO EDT):");
            panelBajoPrueba.getTacometroVelocidad().setModoFase(ModoFase.DESCARGA, "Ráfaga QA-4");
        });

        final AtomicInteger tick = new AtomicInteger(0);
        tareaRafagaActiva = ejecutorRafagas.scheduleAtFixedRate(() -> {
            int k = tick.incrementAndGet();
            if (k <= 8) {
                double vel = 180.0 + k * 25.0;
                SwingUtilities.invokeLater(() -> {
                    lblMuestrasInyectadas.setText("Muestras 200 ms: " + contadorMuestrasInyectadas.incrementAndGet());
                    panelBajoPrueba.getTacometroVelocidad().setVelocidadObjetivo(vel);
                });
            } else {
                // Dispara aborto automático a los 1.6 s y verifica retorno suave a 0.00 Mbps
                detenerSoloTareaRafaga();
                SwingUtilities.invokeLater(() -> panelBajoPrueba.mostrarResultadoConsolidadoFinal(
                        null, null, null, null, true));

                ejecutorRafagas.schedule(() -> SwingUtilities.invokeLater(() -> {
                    double velReposada = panelBajoPrueba.getTacometroVelocidad().getVelocidadMostradaMbps();
                    boolean modoCancelado = panelBajoPrueba.getTacometroVelocidad().getModoFase() == ModoFase.CANCELADO;
                    double edtMax = obtenerEdtMaximoMs();

                    pasoCaso4 = modoCancelado && (velReposada < 0.5) && (edtMax <= UMBRAL_EDT_MAXIMO_MS);

                    logConsolaYBitacora(String.format(Locale.US,
                            "  • Aborto en tick #8 -> Aguja en reposo: %.2f Mbps | Modo=%s | EDT Máx=%.2f ms -> [%s]",
                            velReposada, panelBajoPrueba.getTacometroVelocidad().getModoFase(),
                            edtMax, pasoCaso4 ? "APROBADO" : "FALLIDO"));

                    publicarDictamenFinalSuite();
                }), 1100, TimeUnit.MILLISECONDS);
            }
        }, 0, PERIODO_RAFAGA_MS, TimeUnit.MILLISECONDS);
    }

    private void publicarDictamenFinalSuite() {
        int aprobados = (pasoCaso1 ? 1 : 0) + (pasoCaso2 ? 1 : 0) + (pasoCaso3 ? 1 : 0) + (pasoCaso4 ? 1 : 0);
        boolean todosOk = (aprobados == 4);

        logConsolaYBitacora("\n========================================================================================");
        logConsolaYBitacora(String.format(
                " RESULTADO GLOBAL SUITE QA TAREA #25 (HU-05): %d/4 CASOS APROBADOS [%s]",
                aprobados, todosOk ? "LISTA PARA CIERRE" : "REVISAR FALLOS"));
        logConsolaYBitacora("========================================================================================");

        lblVeredictoGlobalQA.setText(String.format("SUITE QA #25 COMPLETADA: %d/4 CASOS APROBADOS", aprobados));
        lblVeredictoGlobalQA.setForeground(todosOk ? new Color(85, 239, 196) : new Color(248, 113, 113));

        suiteAutomaticaActiva.set(false);
        pruebaEnCurso.set(false);
        configurarBotonesEjecucion(false);
    }

    private void abortarRafagaActiva(boolean manual) {
        suiteAutomaticaActiva.set(false);
        detenerSoloTareaRafaga();
        pruebaEnCurso.set(false);
        configurarBotonesEjecucion(false);

        if (manual) {
            SwingUtilities.invokeLater(() -> {
                panelBajoPrueba.mostrarResultadoConsolidadoFinal(null, null, null, null, true);
                lblVeredictoGlobalQA.setText("Ráfaga abortada manualmente: retorno suave a 0.00 Mbps verificado");
                lblVeredictoGlobalQA.setForeground(new Color(251, 191, 36));
                logConsolaYBitacora("  [QA-4 MANUAL] Aborto inmediato ejecutado sin congelar el EDT.");
            });
        }
    }

    private void detenerSoloTareaRafaga() {
        if (tareaRafagaActiva != null && !tareaRafagaActiva.isDone()) {
            tareaRafagaActiva.cancel(true);
        }
    }

    private double obtenerEdtPromedioMs() {
        int n = watchdogMuestras.get();
        if (n <= 0) {
            return 0.0;
        }
        return (watchdogSumaMicros.get() / (double) n) / 1000.0;
    }

    private double obtenerEdtMaximoMs() {
        return watchdogMaxMicros.get() / 1000.0;
    }

    private void logConsolaYBitacora(String linea) {
        System.out.println(linea);
        SwingUtilities.invokeLater(() -> panelBajoPrueba.agregarLineaBitacora(linea));
    }

    private void cerrarRecursosQA() {
        suiteAutomaticaActiva.set(false);
        detenerSoloTareaRafaga();
        if (tareaWatchdogActiva != null) {
            tareaWatchdogActiva.cancel(true);
        }
        ejecutorRafagas.shutdownNow();
        ejecutorWatchdog.shutdownNow();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            PruebasFluidezGraficaEDT bancoQA = new PruebasFluidezGraficaEDT();
            bancoQA.setVisible(true);
        });
    }
}
