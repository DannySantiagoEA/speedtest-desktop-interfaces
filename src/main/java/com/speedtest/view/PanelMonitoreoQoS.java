package com.speedtest.view;

import com.speedtest.model.MuestraTelemetria;
import com.speedtest.network.ClasificadorQoS.CategoriaQoS;
import com.speedtest.network.ClasificadorQoS.ResultadoDiagnosticoQoS;
import com.speedtest.network.MedidorQoS.ResumenQoS;
import com.speedtest.network.MotorDescargaWorker.ResumenDescarga;
import com.speedtest.network.MotorSubidaWorker.ResumenSubida;
import com.speedtest.view.IndicadorSemicircularQoS.EstadoVisualQoS;
import com.speedtest.view.TacometroVelocidad.ModoFase;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionListener;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;

/**
 * Vista interactiva de supervisión de Telemetría de Red, Instrumentación
 * Virtual, Graficación Continua Sincronizada y Diagnóstico Multivariable (HU-03
 * a HU-06).
 *
 * Estructura modular en pestañas sobre controles operativos persistentes: -
 * Pestaña 1 (HU-05): Rack de instrumentación virtual en vivo (Tacómetro +
 * Displays Ping/Jitter + Semicírculo QoS), Panel de resultados consolidados y
 * Bitácora a 200 ms. - Pestaña 2 (HU-06 / Tarea #27): Curvas temporales 2D
 * sincronizadas con doble eje (Throughput en Mbps vs. Latencia RTT en ms sobre
 * tiempo común en segundos). - Pestaña 3 (HU-06 / Tarea #28): Gráfico de
 * dispersión (Scatter Plot) de latencia individual vs. línea base media, picos
 * de jitter y marcas de paquetes perdidos. - Pestaña 4 (HU-06 / Tarea #29):
 * Diagrama de radar/polar multivariable de QoS proyectando la huella real del
 * ensayo sobre el polígono de referencia SLA.
 */
public class PanelMonitoreoQoS extends JPanel {

    // Paleta de colores semafóricos e institucionales
    private static final Color COLOR_FONDO_PANEL = new Color(245, 247, 250);
    private static final Color COLOR_BORDE_NEUTRO = new Color(210, 216, 224);
    private static final Color COLOR_TEXTO_TITULO = new Color(44, 62, 80);

    private static final Color COLOR_OK_VERDE = new Color(25, 135, 84);
    private static final Color COLOR_BUENA_AZUL = new Color(13, 110, 253);
    private static final Color COLOR_ALERTA_NARANJA = new Color(230, 126, 34);
    private static final Color COLOR_CRITICO_ROJO = new Color(211, 47, 47);
    private static final Color COLOR_QA_SLATE = new Color(44, 62, 80);
    private static final Color COLOR_BOTON_INACTIVO_BG = new Color(222, 226, 230);
    private static final Color COLOR_BOTON_INACTIVO_FG = new Color(130, 138, 145);

    private static final Color COLOR_CONSOLA_BG = new Color(20, 26, 35);
    private static final Color COLOR_CONSOLA_FG = new Color(166, 226, 46);

    // Controles operativos superiores (persistentes sobre todas las pestañas)
    private JSpinner spinnerPaquetesPing;
    private JComboBox<String> comboDuracionThroughput;
    private JButton btnIniciarEnsayoCompleto;
    private JButton btnCancelarEnsayo;
    private JButton btnAutodiagnosticoQA;
    private JProgressBar barraProgresoGlobal;
    private JLabel lblFaseActiva;

    // Contenedor de pestañas analíticas (HU-05 + HU-06)
    private JTabbedPane pestanasVisualizacion;

    // Rack de Instrumentación Virtual (HU-05 / Tareas #22 y #23 / RF-VIS-01)
    private TacometroVelocidad tacometroVelocidad;
    private DisplayDigitalTelemetria displayPingDigital;
    private DisplayDigitalTelemetria displayJitterDigital;
    private IndicadorSemicircularQoS indicadorSemicircularQoS;

    // Panel de tarjetas consolidadas con insignia semafórica QoS (HU-05 / Tarea #24)
    private PanelResultadosConsolidados panelResultadosConsolidados;

    // Consola de serie temporal a 200 ms
    private JTextArea txtBitacoraTelemetria;

    // Diagramas de visualización avanzada (HU-06 / Tareas #27, #28 y #29)
    private PanelGraficaTemporalDual panelGraficaTemporalDual;
    private PanelDispersionLatencia panelDispersionLatencia;
    private PanelRadarQoS panelRadarQoS;

    public PanelMonitoreoQoS() {
        inicializarComponentes();
    }

    private void inicializarComponentes() {
        setLayout(new BorderLayout(8, 6));
        setBackground(COLOR_FONDO_PANEL);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        new LineBorder(new Color(180, 190, 205), 1, true),
                        " Tablero de Instrumentación Virtual, Adquisición Concurrente y Graficación 2D (Δt = 200 ms — HU-03 a HU-06) ",
                        TitledBorder.LEFT,
                        TitledBorder.TOP,
                        new Font("Segoe UI", Font.BOLD, 13),
                        COLOR_TEXTO_TITULO
                ),
                new EmptyBorder(4, 10, 6, 10)
        ));

        // 1. PANEL SUPERIOR: Controles de ejecución y barra de progreso multifase
        JPanel panelSuperior = new JPanel(new BorderLayout(8, 5));
        panelSuperior.setOpaque(false);

        JPanel barraControles = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        barraControles.setOpaque(false);

        JLabel lblPkts = new JLabel("Muestras Ping:");
        lblPkts.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        spinnerPaquetesPing = new JSpinner(new SpinnerNumberModel(15, 5, 100, 5));
        spinnerPaquetesPing.setPreferredSize(new Dimension(62, 28));
        spinnerPaquetesPing.setFont(new Font("Segoe UI", Font.BOLD, 12));

        JLabel lblDuracion = new JLabel("Duración Down/Up:");
        lblDuracion.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        comboDuracionThroughput = new JComboBox<>(new String[]{
            "4 seg (20 muestras / fase)",
            "6 seg (30 muestras / fase - Estándar)",
            "10 seg (50 muestras / fase - Estrés)"
        });
        comboDuracionThroughput.setSelectedIndex(1);
        comboDuracionThroughput.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        comboDuracionThroughput.setPreferredSize(new Dimension(235, 28));

        // Botones estilizados para conservar su color sólido en Windows 11 Look & Feel
        btnIniciarEnsayoCompleto = new JButton("► Iniciar SpeedTest Completo");
        estilizarBotonSolido(btnIniciarEnsayoCompleto, COLOR_OK_VERDE, new Dimension(215, 32), 12);

        btnCancelarEnsayo = new JButton("■ Detener / Cancelar");
        estilizarBotonSolido(btnCancelarEnsayo, COLOR_CRITICO_ROJO, new Dimension(165, 32), 12);

        btnAutodiagnosticoQA = new JButton("[QA] Verificar Fórmulas (#20)");
        estilizarBotonSolido(btnAutodiagnosticoQA, COLOR_QA_SLATE, new Dimension(205, 32), 11);

        // Estado inicial: listo para iniciar (Cancelar deshabilitado en gris suave)
        configurarEstadoEjecucion(false);

        barraControles.add(lblPkts);
        barraControles.add(spinnerPaquetesPing);
        barraControles.add(lblDuracion);
        barraControles.add(comboDuracionThroughput);
        barraControles.add(btnIniciarEnsayoCompleto);
        barraControles.add(btnCancelarEnsayo);
        barraControles.add(btnAutodiagnosticoQA);

        // Barra de fase + progreso: lblFaseActiva en CENTER y barraProgresoGlobal fija en EAST
        JPanel panelProgreso = new JPanel(new BorderLayout(10, 0));
        panelProgreso.setOpaque(false);

        lblFaseActiva = new JLabel("Fase actual: EN ESPERA (Seleccione servidor y pulse Iniciar SpeedTest)");
        lblFaseActiva.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblFaseActiva.setForeground(COLOR_TEXTO_TITULO);

        barraProgresoGlobal = new JProgressBar(0, 100);
        barraProgresoGlobal.setValue(0);
        barraProgresoGlobal.setStringPainted(true);
        barraProgresoGlobal.setString("0% - Listo para iniciar");
        barraProgresoGlobal.setFont(new Font("Segoe UI", Font.BOLD, 11));
        barraProgresoGlobal.setPreferredSize(new Dimension(360, 22));
        barraProgresoGlobal.setMinimumSize(new Dimension(280, 22));
        barraProgresoGlobal.setForeground(COLOR_BUENA_AZUL);

        panelProgreso.add(lblFaseActiva, BorderLayout.CENTER);
        panelProgreso.add(barraProgresoGlobal, BorderLayout.EAST);

        panelSuperior.add(barraControles, BorderLayout.NORTH);
        panelSuperior.add(panelProgreso, BorderLayout.SOUTH);

        // 2. PESTAÑA 1: INSTRUMENTACIÓN VIRTUAL + RESULTADOS CONSOLIDADOS + BITÁCORA (HU-05)
        JPanel panelInstrumentacion = new JPanel(new GridBagLayout());
        panelInstrumentacion.setOpaque(false);
        panelInstrumentacion.setPreferredSize(new Dimension(0, 196));

        tacometroVelocidad = new TacometroVelocidad();
        tacometroVelocidad.setPreferredSize(new Dimension(280, 194));
        tacometroVelocidad.setMinimumSize(new Dimension(225, 175));

        displayPingDigital = new DisplayDigitalTelemetria(
                "PING / LATENCIA (RTT)", "ms", 40.0, 150.0, 200.0);
        displayJitterDigital = new DisplayDigitalTelemetria(
                "FLUCTUACIÓN (JITTER)", "ms", 10.0, 50.0, 60.0);

        JPanel panelDisplaysDigitales = new JPanel(new GridLayout(2, 1, 0, 8));
        panelDisplaysDigitales.setOpaque(false);
        panelDisplaysDigitales.add(displayPingDigital);
        panelDisplaysDigitales.add(displayJitterDigital);

        indicadorSemicircularQoS = new IndicadorSemicircularQoS();
        indicadorSemicircularQoS.setPreferredSize(new Dimension(280, 194));
        indicadorSemicircularQoS.setMinimumSize(new Dimension(220, 175));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.34;
        gbc.insets = new Insets(0, 0, 0, 10);
        panelInstrumentacion.add(tacometroVelocidad, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.32;
        gbc.insets = new Insets(0, 0, 0, 10);
        panelInstrumentacion.add(panelDisplaysDigitales, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.34;
        gbc.insets = new Insets(0, 0, 0, 0);
        panelInstrumentacion.add(indicadorSemicircularQoS, gbc);

        panelResultadosConsolidados = new PanelResultadosConsolidados();

        JPanel bloqueVisualSuperior = new JPanel(new BorderLayout(0, 8));
        bloqueVisualSuperior.setOpaque(false);
        bloqueVisualSuperior.add(panelInstrumentacion, BorderLayout.NORTH);
        bloqueVisualSuperior.add(panelResultadosConsolidados, BorderLayout.CENTER);

        JPanel panelBitacora = new JPanel(new BorderLayout(4, 4));
        panelBitacora.setOpaque(false);

        JLabel lblTituloBitacora = new JLabel("Bitácora de Serie Temporal en Vivo (Muestreo Dinámico Δt = 200 ms — Fases PING, DOWN, UP y Veredicto SLA):");
        lblTituloBitacora.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblTituloBitacora.setForeground(COLOR_TEXTO_TITULO);

        txtBitacoraTelemetria = new JTextArea(7, 80);
        txtBitacoraTelemetria.setEditable(false);
        txtBitacoraTelemetria.setBackground(COLOR_CONSOLA_BG);
        txtBitacoraTelemetria.setForeground(COLOR_CONSOLA_FG);
        txtBitacoraTelemetria.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtBitacoraTelemetria.setText(
                "========================================================================================\n"
                + " SPEEDTEST DESKTOP - MOTOR CONCURRENTE DE TELEMETRÍA (Δt = 200 ms / 5 Hz)\n"
                + " Presione [► Iniciar SpeedTest Completo] para evaluar Ping, Descarga, Subida y SLA,\n"
                + " y explore las pestañas [2. Curvas 2D], [3. Dispersión] y [4. Radar QoS vs. SLA].\n"
                + "========================================================================================\n"
        );

        JScrollPane scrollBitacora = new JScrollPane(txtBitacoraTelemetria);
        scrollBitacora.setBorder(new LineBorder(new Color(60, 70, 85), 1));
        scrollBitacora.setPreferredSize(new Dimension(0, 150));
        scrollBitacora.setMinimumSize(new Dimension(0, 125));

        panelBitacora.add(lblTituloBitacora, BorderLayout.NORTH);
        panelBitacora.add(scrollBitacora, BorderLayout.CENTER);

        // Panel desplazable vertical para que siempre permita bajar hasta la consola
        PanelDesplazableVertical tabInstrumentacion = new PanelDesplazableVertical(new BorderLayout(8, 8));
        tabInstrumentacion.setBackground(COLOR_FONDO_PANEL);
        tabInstrumentacion.setBorder(new EmptyBorder(6, 6, 8, 6));
        tabInstrumentacion.add(bloqueVisualSuperior, BorderLayout.NORTH);
        tabInstrumentacion.add(panelBitacora, BorderLayout.CENTER);

        JScrollPane scrollTabInstrumentacion = new JScrollPane(
                tabInstrumentacion,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );
        scrollTabInstrumentacion.setBorder(BorderFactory.createEmptyBorder());
        scrollTabInstrumentacion.getViewport().setBackground(COLOR_FONDO_PANEL);
        scrollTabInstrumentacion.getVerticalScrollBar().setUnitIncrement(16);

        // 3. PESTAÑA 2: CURVAS TEMPORALES 2D SINCRONIZADAS CON DOBLE EJE (HU-06 / TAREA #27)
        panelGraficaTemporalDual = new PanelGraficaTemporalDual();
        JPanel tabGraficaDual = new JPanel(new BorderLayout());
        tabGraficaDual.setBackground(COLOR_FONDO_PANEL);
        tabGraficaDual.setBorder(new EmptyBorder(6, 4, 4, 4));
        tabGraficaDual.add(panelGraficaTemporalDual, BorderLayout.CENTER);

        // 4. PESTAÑA 3: GRÁFICO DE DISPERSIÓN DE LATENCIA VS. MEDIA (HU-06 / TAREA #28)
        panelDispersionLatencia = new PanelDispersionLatencia();
        JPanel tabDispersion = new JPanel(new BorderLayout());
        tabDispersion.setBackground(COLOR_FONDO_PANEL);
        tabDispersion.setBorder(new EmptyBorder(6, 4, 4, 4));
        tabDispersion.add(panelDispersionLatencia, BorderLayout.CENTER);

        // 5. PESTAÑA 4: DIAGRAMA DE RADAR / POLAR MULTIVARIABLE QoS VS. SLA (HU-06 / TAREA #29)
        panelRadarQoS = new PanelRadarQoS();
        JPanel tabRadar = new JPanel(new BorderLayout());
        tabRadar.setBackground(COLOR_FONDO_PANEL);
        tabRadar.setBorder(new EmptyBorder(6, 4, 4, 4));
        tabRadar.add(panelRadarQoS, BorderLayout.CENTER);

        pestanasVisualizacion = new JTabbedPane();
        pestanasVisualizacion.setFont(new Font("Segoe UI", Font.BOLD, 12));
        pestanasVisualizacion.addTab("1. Instrumentación Virtual y Consola (HU-05)", scrollTabInstrumentacion);
        pestanasVisualizacion.addTab("2. Curvas 2D: Throughput vs. RTT (HU-06)", tabGraficaDual);
        pestanasVisualizacion.addTab("3. Dispersión de Latencia: Scatter Plot (HU-06)", tabDispersion);
        pestanasVisualizacion.addTab("4. Diagrama Radar: QoS vs. SLA (HU-06)", tabRadar);

        add(panelSuperior, BorderLayout.NORTH);
        add(pestanasVisualizacion, BorderLayout.CENTER);
    }

    /**
     * Contenedor Scrollable que se ajusta siempre al ancho del viewport y
     * habilita desplazamiento vertical solo cuando el contenido supera la
     * altura visible.
     */
    private static class PanelDesplazableVertical extends JPanel implements Scrollable {

        PanelDesplazableVertical(BorderLayout layout) {
            super(layout);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(48, visibleRect.height - 24);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            if (getParent() instanceof JViewport) {
                return getParent().getHeight() > getPreferredSize().height;
            }
            return false;
        }
    }

    /**
     * Configura un JButton para que en Windows 11 pinte su color de fondo
     * sólido sin ser sobreescrito por el degradado claro del Look & Feel
     * nativo.
     */
    private void estilizarBotonSolido(JButton boton, Color colorFondo, Dimension dimension, int tamanoFuente) {
        boton.setFont(new Font("Segoe UI", Font.BOLD, tamanoFuente));
        boton.setBackground(colorFondo);
        boton.setForeground(Color.WHITE);
        boton.setFocusPainted(false);
        boton.setContentAreaFilled(false);
        boton.setOpaque(true);
        boton.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(colorFondo.darker(), 1, true),
                new EmptyBorder(4, 10, 4, 10)
        ));
        boton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        boton.setPreferredSize(dimension);
    }

    private void aplicarAparienciaEstadoBoton(JButton boton, boolean habilitado, Color colorActivo) {
        boton.setEnabled(habilitado);
        if (habilitado) {
            boton.setBackground(colorActivo);
            boton.setForeground(Color.WHITE);
            boton.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(colorActivo.darker(), 1, true),
                    new EmptyBorder(4, 10, 4, 10)
            ));
        } else {
            boton.setBackground(COLOR_BOTON_INACTIVO_BG);
            boton.setForeground(COLOR_BOTON_INACTIVO_FG);
            boton.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(COLOR_BORDE_NEUTRO, 1, true),
                    new EmptyBorder(4, 10, 4, 10)
            ));
        }
    }

    private void actualizarTextoFaseActiva(String texto) {
        lblFaseActiva.setText(texto);
        lblFaseActiva.setToolTipText(texto);
    }

    // =========================================================================
    // MÉTODOS DE ENLACE DE EVENTOS Y ACCESO A INSTRUMENTOS / GRÁFICAS
    // =========================================================================
    public void addIniciarSondeoListener(ActionListener listener) {
        btnIniciarEnsayoCompleto.addActionListener(listener);
    }

    public void addCancelarSondeoListener(ActionListener listener) {
        btnCancelarEnsayo.addActionListener(listener);
    }

    public void addAutodiagnosticoQAListener(ActionListener listener) {
        btnAutodiagnosticoQA.addActionListener(listener);
    }

    public int getCantidadPaquetesConfigurada() {
        return (Integer) spinnerPaquetesPing.getValue();
    }

    public int getDuracionThroughputMs() {
        int idx = comboDuracionThroughput.getSelectedIndex();
        if (idx == 0) {
            return 4000;
        }
        if (idx == 2) {
            return 10000;
        }
        return 6000;
    }

    public TacometroVelocidad getTacometroVelocidad() {
        return tacometroVelocidad;
    }

    public DisplayDigitalTelemetria getDisplayPingDigital() {
        return displayPingDigital;
    }

    public DisplayDigitalTelemetria getDisplayJitterDigital() {
        return displayJitterDigital;
    }

    public IndicadorSemicircularQoS getIndicadorSemicircularQoS() {
        return indicadorSemicircularQoS;
    }

    public PanelResultadosConsolidados getPanelResultadosConsolidados() {
        return panelResultadosConsolidados;
    }

    public PanelGraficaTemporalDual getPanelGraficaTemporalDual() {
        return panelGraficaTemporalDual;
    }

    public PanelDispersionLatencia getPanelDispersionLatencia() {
        return panelDispersionLatencia;
    }

    public PanelRadarQoS getPanelRadarQoS() {
        return panelRadarQoS;
    }

    public JTabbedPane getPestanasVisualizacion() {
        return pestanasVisualizacion;
    }

    public void configurarEstadoEjecucion(boolean enCurso) {
        spinnerPaquetesPing.setEnabled(!enCurso);
        comboDuracionThroughput.setEnabled(!enCurso);

        aplicarAparienciaEstadoBoton(btnIniciarEnsayoCompleto, !enCurso, COLOR_OK_VERDE);
        aplicarAparienciaEstadoBoton(btnAutodiagnosticoQA, !enCurso, COLOR_QA_SLATE);
        aplicarAparienciaEstadoBoton(btnCancelarEnsayo, enCurso, COLOR_CRITICO_ROJO);
    }

    // =========================================================================
    // MÉTODOS DE ACTUALIZACIÓN VISUAL EN EL EDT (FASES PING, DOWN, UP Y QoS)
    // =========================================================================
    public void prepararNuevoEnsayo(String host, int puerto, int totalPaquetesPing, int duracionFaseMs) {
        // Reiniciar los 3 instrumentos virtuales (HU-05)
        tacometroVelocidad.reiniciar();
        tacometroVelocidad.setModoFase(ModoFase.PING, "Sondeo RTT (" + host + ")");
        displayPingDigital.reiniciar("Sondeando " + host + ":" + puerto + "...");
        displayJitterDigital.reiniciar("Calculando |RTT_i - RTT_{i-1}|...");
        indicadorSemicircularQoS.reiniciar();

        // Reiniciar tarjetas consolidadas e insignia semafórica (Tarea #24)
        panelResultadosConsolidados.prepararParaNuevoEnsayo();

        // Reiniciar gráficas sincronizadas, scatter plot y diagrama de radar (HU-06)
        String etiquetaDestino = host + ":" + puerto;
        panelGraficaTemporalDual.prepararNuevoEnsayo(etiquetaDestino);
        panelDispersionLatencia.prepararNuevoEnsayo(etiquetaDestino);
        panelRadarQoS.prepararNuevoEnsayo(etiquetaDestino);

        barraProgresoGlobal.setValue(0);
        barraProgresoGlobal.setForeground(COLOR_BUENA_AZUL);
        barraProgresoGlobal.setString("0% - Iniciando Fase 1/3 (Ping / RTT)");
        actualizarTextoFaseActiva(String.format("Fase 1/3 [PING]: Sondeando %s:%d (%d muestras a 200 ms)...",
                host, puerto, totalPaquetesPing));

        txtBitacoraTelemetria.setText("");
        agregarLineaBitacora(String.format(
                "=== INICIANDO ENSAYO INTEGRAL SPEEDTEST DESKTOP [Destino: %s:%d] ===", host, puerto));
        agregarLineaBitacora(String.format(
                "Configuración -> Muestras Ping: %d | Duración por fase Throughput: %.1f s | Δt = 200 ms",
                totalPaquetesPing, duracionFaseMs / 1000.0));
        agregarLineaBitacora("----------------------------------------------------------------------------------------");
        agregarLineaBitacora(">>> FASE 1/3: SONDEO DE LATENCIA (RTT), JITTER Y PÉRDIDA DE PAQUETES...");
    }

    /**
     * Actualiza en tiempo real los displays digitales, el Bloque de Calidad, la
     * gráfica dual 2D y el Scatter Plot de dispersión de latencia (Fase 1:
     * PING).
     */
    public void actualizarMuestraEnVivo(MuestraTelemetria muestra, ResumenQoS resumen,
            int porcentajeFase, int totalPaquetes) {
        int progresoGlobal = Math.min(33, Math.round(porcentajeFase * 0.33f));
        barraProgresoGlobal.setValue(progresoGlobal);
        barraProgresoGlobal.setString(String.format("%d%% - Fase 1/3 (Ping %d/%d)",
                progresoGlobal, resumen.getPaquetesEnviados(), totalPaquetes));

        boolean sinRespuestaTotal = (resumen.getPaquetesRecibidos() == 0 && resumen.getPaquetesPerdidos() > 0);

        // 1. Displays digitales dinámicos de Ping y Jitter (Tarea #23)
        if (sinRespuestaTotal) {
            displayPingDigital.marcarSinRespuesta(String.format(Locale.US,
                    "Pérdida: %.1f%% (%d/%d perdidos)",
                    resumen.getPorcentajePerdida(), resumen.getPaquetesPerdidos(), resumen.getPaquetesEnviados()));
            displayJitterDigital.marcarSinRespuesta("Sin ecos válidos para calcular |ΔRTT|");
        } else {
            displayPingDigital.actualizarLectura(
                    resumen.getRttPromedioMs(),
                    String.format(Locale.US, "Mín: %.2f ms | Máx: %.2f ms | Loss: %.1f%%",
                            resumen.getRttMinimoMs(), resumen.getRttMaximoMs(), resumen.getPorcentajePerdida())
            );
            displayJitterDigital.actualizarLectura(
                    resumen.getJitterAcumuladoMs(),
                    String.format(Locale.US, "Último |ΔRTT|: %.2f ms | Rec: %d/%d",
                            resumen.getJitterInstantaneoMs(), resumen.getPaquetesRecibidos(), resumen.getPaquetesEnviados())
            );
        }

        // 2. Estado del tacómetro durante sondeo RTT
        tacometroVelocidad.setModoFase(
                ModoFase.PING,
                String.format(Locale.US, "RTT: %.1f ms | Loss: %.1f%%",
                        resumen.getRttPromedioMs(), resumen.getPorcentajePerdida())
        );

        // 3. Bloque de Calidad en el panel de resultados consolidados (Tarea #24)
        panelResultadosConsolidados.actualizarCalidadEnVivo(resumen);

        // 4. Eje Y secundario (RTT en ms) de la gráfica temporal 2D sincronizada (Tarea #27)
        panelGraficaTemporalDual.registrarMuestraPing(
                muestra.getTiempoTranscurridoSeg(),
                muestra.getLatenciaInstMs(),
                muestra.isPaquetePerdido(),
                resumen.getRttPromedioMs()
        );

        // 5. Gráfico de dispersión (Scatter Plot) de latencia individual vs. media (Tarea #28)
        panelDispersionLatencia.registrarMuestraLatencia(
                resumen.getPaquetesEnviados(),
                muestra.getTiempoTranscurridoSeg(),
                muestra.getLatenciaInstMs(),
                muestra.isPaquetePerdido(),
                resumen.getRttPromedioMs(),
                resumen.getJitterAcumuladoMs()
        );

        agregarLineaBitacora("  " + muestra.toString());
    }

    /**
     * Tareas #23 y #29: Actualiza dinámicamente el indicador semicircular de
     * QoS y la huella preliminar del diagrama de radar conforme avanzan las
     * fases.
     */
    public void actualizarIndicadorQoSEnVivo(ResultadoDiagnosticoQoS diagnosticoParcial, String etiquetaFase) {
        if (diagnosticoParcial == null) {
            return;
        }
        String subtitulo = (etiquetaFase != null)
                ? etiquetaFase + (diagnosticoParcial.isCumpleSla() ? " | SLA OK" : " | Alerta SLA")
                : "Evaluando calidad en vivo...";
        indicadorSemicircularQoS.actualizarQoS(
                diagnosticoParcial.getIndiceGlobalQoS(),
                diagnosticoParcial.getCategoria(),
                subtitulo
        );
        panelRadarQoS.actualizarDiagnosticoEnVivo(diagnosticoParcial, etiquetaFase);
    }

    /**
     * Anuncia el inicio de la Fase 2 (Descarga a 200 ms).
     */
    public void anunciarInicioFaseDescarga(String host, int puerto) {
        tacometroVelocidad.reiniciarPico();
        tacometroVelocidad.setVelocidadObjetivo(0.0);
        tacometroVelocidad.setModoFase(ModoFase.DESCARGA, "Midiendo Download (200 ms)...");

        panelResultadosConsolidados.actualizarEstadoFaseBanner(
                "Fase 2/3: Midiendo caudal de descarga sostenido (Δt = 200 ms)...");

        panelGraficaTemporalDual.marcarInicioFaseDescarga();

        actualizarTextoFaseActiva(String.format("Fase 2/3 [DOWNLOAD]: Recibiendo flujo binario desde %s:%d (Δt = 200 ms)...",
                host, puerto));
        barraProgresoGlobal.setValue(34);
        barraProgresoGlobal.setString("34% - Iniciando Fase 2/3 (Descarga)");
        agregarLineaBitacora("----------------------------------------------------------------------------------------");
        agregarLineaBitacora(">>> FASE 2/3: MUESTREO DINÁMICO DE TASA DE DESCARGA (Velocidad = Bytes*8 / Δt*10^6)...");
    }

    /**
     * Actualiza en tiempo real el tacómetro, la tarjeta Download y la curva de
     * Descarga (Eje Y1).
     */
    public void actualizarMuestraDescargaEnVivo(MuestraTelemetria muestra, ResumenDescarga resumen, int porcentajeFase) {
        int progresoGlobal = 33 + Math.min(33, Math.round(porcentajeFase * 0.33f));
        barraProgresoGlobal.setValue(progresoGlobal);
        barraProgresoGlobal.setString(String.format("%d%% - Fase 2/3 (Descarga: %.2f Mbps)",
                progresoGlobal, muestra.getVelocidadInstMbps()));

        tacometroVelocidad.setVelocidadObjetivo(muestra.getVelocidadInstMbps());
        panelResultadosConsolidados.actualizarDescargaEnVivo(muestra, resumen);

        panelGraficaTemporalDual.registrarMuestraDescarga(
                muestra.getTiempoTranscurridoSeg(),
                muestra.getVelocidadInstMbps()
        );

        agregarLineaBitacora("  " + muestra.toString());
    }

    /**
     * Anuncia el inicio de la Fase 3 (Subida a 200 ms).
     */
    public void anunciarInicioFaseSubida(String host, int puerto) {
        tacometroVelocidad.reiniciarPico();
        tacometroVelocidad.setVelocidadObjetivo(0.0);
        tacometroVelocidad.setModoFase(ModoFase.SUBIDA, "Midiendo Upload (200 ms)...");

        panelResultadosConsolidados.actualizarEstadoFaseBanner(
                "Fase 3/3: Midiendo caudal de subida desde memoria RAM (Δt = 200 ms)...");

        panelGraficaTemporalDual.marcarInicioFaseSubida();

        actualizarTextoFaseActiva(String.format("Fase 3/3 [UPLOAD]: Transmitiendo bloques en memoria hacia %s:%d (Δt = 200 ms)...",
                host, puerto));
        barraProgresoGlobal.setValue(67);
        barraProgresoGlobal.setString("67% - Iniciando Fase 3/3 (Subida)");
        agregarLineaBitacora("----------------------------------------------------------------------------------------");
        agregarLineaBitacora(">>> FASE 3/3: TRANSFERENCIA DE BLOQUES EN MEMORIA PARA TASA DE SUBIDA (Δt = 200 ms)...");
    }

    /**
     * Actualiza en tiempo real el tacómetro, la tarjeta Upload y la curva de
     * Subida (Eje Y1).
     */
    public void actualizarMuestraSubidaEnVivo(MuestraTelemetria muestra, ResumenSubida resumen, int porcentajeFase) {
        int progresoGlobal = 66 + Math.min(34, Math.round(porcentajeFase * 0.34f));
        barraProgresoGlobal.setValue(progresoGlobal);
        barraProgresoGlobal.setString(String.format("%d%% - Fase 3/3 (Subida: %.2f Mbps)",
                progresoGlobal, muestra.getVelocidadInstMbps()));

        tacometroVelocidad.setVelocidadObjetivo(muestra.getVelocidadInstMbps());
        panelResultadosConsolidados.actualizarSubidaEnVivo(muestra, resumen);

        panelGraficaTemporalDual.registrarMuestraSubida(
                muestra.getTiempoTranscurridoSeg(),
                muestra.getVelocidadInstMbps()
        );

        agregarLineaBitacora("  " + muestra.toString());
    }

    /**
     * Presenta el dictamen consolidado de la prueba completa sincronizando el
     * rack de instrumentos (Tareas #22-#23), el panel de tarjetas consolidadas
     * (Tarea #24) y el diagrama de radar QoS vs. SLA (Tarea #29).
     */
    public void mostrarResultadoConsolidadoFinal(ResumenQoS resPing,
            ResumenDescarga resDown,
            ResumenSubida resUp,
            ResultadoDiagnosticoQoS diagnosticoQoS,
            boolean cancelado) {

        panelResultadosConsolidados.mostrarResultadosFinales(
                resPing, resDown, resUp, diagnosticoQoS, cancelado);

        if (cancelado) {
            tacometroVelocidad.reiniciarPico();
            tacometroVelocidad.setVelocidadObjetivo(0.0);
            tacometroVelocidad.setModoFase(ModoFase.CANCELADO, "Aborto seguro (RF-ADQ-05)");

            indicadorSemicircularQoS.setEstadoEspecial(
                    EstadoVisualQoS.CANCELADO, 0.0, "Ensayo abortado (RF-ADQ-05)");

            panelRadarQoS.mostrarCancelado();

            actualizarTextoFaseActiva("Fase actual: ENSAYO CANCELADO POR EL OPERADOR (Sockets cerrados de forma segura)");
            barraProgresoGlobal.setForeground(COLOR_ALERTA_NARANJA);
            barraProgresoGlobal.setString("ABORTADO MANUALMENTE (RF-ADQ-05)");

            agregarLineaBitacora("----------------------------------------------------------------------------------------");
            agregarLineaBitacora("[RF-ADQ-05] ENSAYO INTERRUMPIDO MANUALMENTE. Descriptores TCP/HTTP cerrados con éxito.");
            return;
        }

        double downProm = (resDown != null) ? resDown.getVelocidadPromedioMbps() : 0.0;
        double upProm = (resUp != null) ? resUp.getVelocidadPromedioMbps() : 0.0;

        if (downProm <= 0.0 && upProm <= 0.0) {
            tacometroVelocidad.reiniciarPico();
            tacometroVelocidad.setVelocidadObjetivo(0.0);
            tacometroVelocidad.setModoFase(ModoFase.ERROR, "Sin respuesta del destino");
        } else {
            tacometroVelocidad.reiniciarPico();
            tacometroVelocidad.setVelocidadObjetivo(downProm);
            tacometroVelocidad.setModoFase(
                    ModoFase.COMPLETADO,
                    String.format(Locale.US, "Down %.1f | Up %.1f Mbps", downProm, upProm)
            );
        }

        indicadorSemicircularQoS.actualizarQoS(
                diagnosticoQoS.getIndiceGlobalQoS(),
                diagnosticoQoS.getCategoria(),
                "SLA: " + (diagnosticoQoS.isCumpleSla() ? "CUMPLE" : "INCUMPLE")
        );

        // Proyectar la huella definitiva sobre el polígono de contrato SLA (Tarea #29)
        panelRadarQoS.mostrarDiagnosticoFinal(diagnosticoQoS);

        barraProgresoGlobal.setValue(100);
        Color colorCategoria = obtenerColorPorCategoria(diagnosticoQoS.getCategoria());
        barraProgresoGlobal.setForeground(colorCategoria);
        barraProgresoGlobal.setString(String.format("100%% - COMPLETADO | Calificación QoS: %s (%.1f/100)",
                diagnosticoQoS.getCalificacionTexto().toUpperCase(), diagnosticoQoS.getIndiceGlobalQoS()));

        actualizarTextoFaseActiva(String.format("Ensayo Finalizado: %s | SLA: %s | %s",
                diagnosticoQoS.getCalificacionTexto().toUpperCase(),
                diagnosticoQoS.isCumpleSla() ? "CUMPLE" : "INCUMPLE",
                diagnosticoQoS.getDiagnosticoTecnico()));

        agregarLineaBitacora("========================================================================================");
        agregarLineaBitacora(" RESUMEN CONSOLIDADO DEL ENSAYO (HU-03 + HU-04):");
        if (resPing != null) {
            agregarLineaBitacora("  • CALIDAD DE CANAL : " + resPing.toString());
        }
        if (resDown != null) {
            agregarLineaBitacora("  • TASA DE DESCARGA : " + resDown.toString());
        }
        if (resUp != null) {
            agregarLineaBitacora("  • TASA DE SUBIDA   : " + resUp.toString());
        }
        agregarLineaBitacora("  • VEREDICTO QoS SLA: " + diagnosticoQoS.toString());
        agregarLineaBitacora("========================================================================================");
    }

    /**
     * Refleja un error crítico de resolución DNS o red en todo el tablero.
     */
    public void mostrarErrorRed(String mensajeError) {
        tacometroVelocidad.reiniciarPico();
        tacometroVelocidad.setVelocidadObjetivo(0.0);
        tacometroVelocidad.setModoFase(ModoFase.ERROR, "Fallo de conexión / DNS");

        displayPingDigital.marcarSinRespuesta("Error DNS / Red");
        displayJitterDigital.marcarSinRespuesta("Sin muestras válidas");
        indicadorSemicircularQoS.setEstadoEspecial(
                EstadoVisualQoS.ERROR, 0.0, "Fallo de conexión / DNS");

        panelResultadosConsolidados.mostrarErrorRed(mensajeError);
        panelRadarQoS.mostrarErrorRed(mensajeError);

        actualizarTextoFaseActiva("Error de Red: " + mensajeError);
        barraProgresoGlobal.setForeground(COLOR_CRITICO_ROJO);
        barraProgresoGlobal.setString("ERROR DE RED");

        agregarLineaBitacora("  [ERROR DE RED] " + mensajeError);
    }

    public void agregarLineaBitacora(String linea) {
        txtBitacoraTelemetria.append(linea + "\n");
        txtBitacoraTelemetria.setCaretPosition(txtBitacoraTelemetria.getDocument().getLength());
    }

    public void limpiarBitacora() {
        txtBitacoraTelemetria.setText("");
    }

    private Color obtenerColorPorCategoria(CategoriaQoS cat) {
        if (cat == null) {
            return COLOR_BORDE_NEUTRO;
        }
        switch (cat) {
            case EXCELENTE:
                return COLOR_OK_VERDE;
            case BUENA:
                return COLOR_BUENA_AZUL;
            case DEGRADADA:
                return COLOR_ALERTA_NARANJA;
            case CRITICA:
            default:
                return COLOR_CRITICO_ROJO;
        }
    }
}
