package com.speedtest.view;

import com.speedtest.network.ClasificadorQoS;
import com.speedtest.network.ClasificadorQoS.CategoriaQoS;
import com.speedtest.network.ClasificadorQoS.ResultadoDiagnosticoQoS;
import com.speedtest.network.ClasificadorQoS.UmbralesSLA;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

/**
 * Tarea #29 (HU-06 / RF-VIS-04): Diagrama de radar/polar vectorial (Graphics2D)
 * para la evaluación multivariable de Calidad de Servicio (QoS) frente a los
 * umbrales de referencia del contrato SLA.
 *
 * Normaliza en escala [0..100] las 4 dimensiones principales: - Throughput
 * (Download/Upload ponderado, con opción de desglose a 5 ejes) - Latencia (RTT
 * medio) - Jitter (Fluctuación de fase) - Packet Loss (Integridad de entrega de
 * paquetes)
 *
 * Proyecta la huella real del ensayo sobre el polígono contractual de
 * referencia SLA (70 pts) y el anillo de desempeño óptimo (85 pts) con
 * interpolación suave.
 */
public class PanelRadarQoS extends JPanel {

    // Niveles de referencia poligonal en la escala normalizada [0..100]
    private static final double NIVEL_POLIGONO_SLA = 70.0;       // Cumplimiento mínimo SLA (BUENA)
    private static final double NIVEL_OBJETIVO_OPTIMO = 85.0;    // Nivel óptimo (EXCELENTE)

    // Paleta oscura técnica (unificada con los instrumentos de HU-05 y gráficas de HU-06)
    private static final Color COLOR_FONDO_EXTERIOR = new Color(15, 23, 42);
    private static final Color COLOR_FONDO_PANEL_DER = new Color(19, 28, 49);
    private static final Color COLOR_BORDE_TARJETA = new Color(30, 41, 59);
    private static final Color COLOR_GRILLA = new Color(51, 65, 85);
    private static final Color COLOR_TEXTO_CLARO = new Color(241, 245, 249);
    private static final Color COLOR_TEXTO_SEC = new Color(148, 163, 184);

    // Colores de referencia SLA y categorías QoS
    private static final Color COLOR_POLIGONO_SLA = new Color(56, 189, 248);       // Azul cielo (Contrato SLA 70 pts)
    private static final Color COLOR_POLIGONO_OPTIMO = new Color(16, 185, 129);    // Verde esmeralda (Óptimo 85 pts)
    private static final Color COLOR_EXCELENTE = new Color(16, 185, 129);
    private static final Color COLOR_BUENA = new Color(59, 130, 246);
    private static final Color COLOR_DEGRADADA = new Color(245, 158, 11);
    private static final Color COLOR_CRITICA = new Color(239, 68, 68);
    private static final Color COLOR_NEUTRO = new Color(100, 116, 139);

    // Controles interactivos superiores
    private JCheckBox chkMostrarPoligonoSla;
    private JCheckBox chkMostrarAnilloOptimo;
    private JCheckBox chkDesglosarDownUp;
    private JLabel lblResumenVeredicto;

    // Lienzo vectorial del radar (izquierda)
    private final LienzoRadarPolar lienzoRadar;

    // Panel lateral de auditoría SLA por dimensión (derecha)
    private JLabel lblTituloDestino;
    private JLabel lblIndiceGlobal;
    private JLabel lblCategoriaSla;
    private JLabel lblDiagnosticoLateral;
    private TarjetaDimensionSLA cardThroughput;
    private TarjetaDimensionSLA cardLatencia;
    private TarjetaDimensionSLA cardJitter;
    private TarjetaDimensionSLA cardPerdida;

    private final UmbralesSLA umbralesRef = UmbralesSLA.obtenerPerfilEstandar();
    private String destinoActual = "En espera";

    public PanelRadarQoS() {
        this.lienzoRadar = new LienzoRadarPolar();
        inicializarLayoutYControles();
    }

    private void inicializarLayoutYControles() {
        setLayout(new BorderLayout(0, 0));
        setBackground(COLOR_FONDO_EXTERIOR);
        setDoubleBuffered(true);
        setBorder(new LineBorder(COLOR_BORDE_TARJETA, 1, true));

        // 1. BARRA SUPERIOR DE CONTROLES DEL RADAR
        JPanel barraControles = new JPanel(new BorderLayout(8, 0));
        barraControles.setBackground(new Color(20, 30, 52));
        barraControles.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COLOR_BORDE_TARJETA),
                new EmptyBorder(5, 10, 5, 10)
        ));

        JPanel panelChecks = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        panelChecks.setOpaque(false);

        chkMostrarPoligonoSla = crearCheck("Polígono Contrato SLA (70 pts)", COLOR_POLIGONO_SLA, true);
        chkMostrarAnilloOptimo = crearCheck("Meta Óptima (85 pts)", COLOR_POLIGONO_OPTIMO, true);
        chkDesglosarDownUp = crearCheck("Modo 5 Ejes (Desglosar Down / Up)", COLOR_TEXTO_CLARO, false);

        chkMostrarPoligonoSla.addActionListener(e
                -> lienzoRadar.setMostrarPoligonoSla(chkMostrarPoligonoSla.isSelected()));
        chkMostrarAnilloOptimo.addActionListener(e
                -> lienzoRadar.setMostrarAnilloOptimo(chkMostrarAnilloOptimo.isSelected()));
        chkDesglosarDownUp.addActionListener(e
                -> lienzoRadar.setModoCincoEjes(chkDesglosarDownUp.isSelected()));

        panelChecks.add(chkMostrarPoligonoSla);
        panelChecks.add(chkMostrarAnilloOptimo);
        panelChecks.add(chkDesglosarDownUp);

        lblResumenVeredicto = new JLabel("QoS: SIN EVALUAR | Huella SLA: Pendiente");
        lblResumenVeredicto.setFont(new Font("Consolas", Font.BOLD, 11));
        lblResumenVeredicto.setForeground(COLOR_TEXTO_SEC);

        barraControles.add(panelChecks, BorderLayout.WEST);
        barraControles.add(lblResumenVeredicto, BorderLayout.EAST);

        // 2. PANEL DERECHO DE AUDITORÍA MULTIVARIABLE CONTRA CONTRATO SLA
        JPanel panelDerecho = new JPanel(new BorderLayout(0, 6));
        panelDerecho.setBackground(COLOR_FONDO_PANEL_DER);
        panelDerecho.setPreferredSize(new Dimension(365, 0));
        panelDerecho.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, COLOR_BORDE_TARJETA),
                new EmptyBorder(8, 10, 8, 10)
        ));

        // Cabecera compacta de veredicto del panel derecho
        JPanel cabeceraDer = new JPanel(new GridLayout(3, 1, 0, 1));
        cabeceraDer.setOpaque(false);
        cabeceraDer.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_TARJETA, 1, true),
                new EmptyBorder(6, 9, 6, 9)
        ));

        lblTituloDestino = new JLabel("AUDITORÍA SLA MULTIVARIABLE [En espera]", SwingConstants.LEFT);
        lblTituloDestino.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblTituloDestino.setForeground(COLOR_TEXTO_SEC);

        lblIndiceGlobal = new JLabel("--.- / 100 pts", SwingConstants.LEFT);
        lblIndiceGlobal.setFont(new Font("Consolas", Font.BOLD, 19));
        lblIndiceGlobal.setForeground(COLOR_TEXTO_CLARO);

        lblCategoriaSla = new JLabel("CATEGORÍA: SIN EVALUAR | SLA: PENDIENTE", SwingConstants.LEFT);
        lblCategoriaSla.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblCategoriaSla.setForeground(COLOR_TEXTO_SEC);

        cabeceraDer.add(lblTituloDestino);
        cabeceraDer.add(lblIndiceGlobal);
        cabeceraDer.add(lblCategoriaSla);

        // 4 tarjetas de dimensión normalizada dentro de contenedor desplazable (cero aplastamiento)
        PanelListaDesplazable listaDimensiones = new PanelListaDesplazable();
        listaDimensiones.setLayout(new BoxLayout(listaDimensiones, BoxLayout.Y_AXIS));
        listaDimensiones.setBackground(COLOR_FONDO_PANEL_DER);
        listaDimensiones.setBorder(new EmptyBorder(1, 0, 1, 2));

        cardThroughput = new TarjetaDimensionSLA(
                "1. THROUGHPUT (DOWN / UP)",
                String.format(Locale.US, "SLA: >= %.0f / %.0f Mbps",
                        umbralesRef.getDescargaBuenaMbps(), umbralesRef.getSubidaBuenaMbps()));
        cardLatencia = new TarjetaDimensionSLA(
                "2. LATENCIA MEDIA (RTT)",
                String.format(Locale.US, "SLA: <= %.0f ms", umbralesRef.getRttBuenoMs()));
        cardJitter = new TarjetaDimensionSLA(
                "3. FLUCTUACIÓN (JITTER)",
                String.format(Locale.US, "SLA: <= %.0f ms", umbralesRef.getJitterBuenoMs()));
        cardPerdida = new TarjetaDimensionSLA(
                "4. PACKET LOSS (INTEGRIDAD)",
                String.format(Locale.US, "SLA: <= %.1f %%", umbralesRef.getPerdidaBuenaPct()));

        listaDimensiones.add(cardThroughput);
        listaDimensiones.add(Box.createVerticalStrut(6));
        listaDimensiones.add(cardLatencia);
        listaDimensiones.add(Box.createVerticalStrut(6));
        listaDimensiones.add(cardJitter);
        listaDimensiones.add(Box.createVerticalStrut(6));
        listaDimensiones.add(cardPerdida);

        JScrollPane scrollDimensiones = new JScrollPane(
                listaDimensiones,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );
        scrollDimensiones.setBorder(BorderFactory.createEmptyBorder());
        scrollDimensiones.getViewport().setBackground(COLOR_FONDO_PANEL_DER);
        scrollDimensiones.getVerticalScrollBar().setUnitIncrement(14);

        // Diagnóstico textual al pie
        lblDiagnosticoLateral = new JLabel("<html><i>Ejecute un ensayo completo para proyectar la huella real de QoS sobre el polígono SLA.</i></html>");
        lblDiagnosticoLateral.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        lblDiagnosticoLateral.setForeground(COLOR_TEXTO_SEC);
        lblDiagnosticoLateral.setBorder(new EmptyBorder(3, 2, 0, 2));

        panelDerecho.add(cabeceraDer, BorderLayout.NORTH);
        panelDerecho.add(scrollDimensiones, BorderLayout.CENTER);
        panelDerecho.add(lblDiagnosticoLateral, BorderLayout.SOUTH);

        add(barraControles, BorderLayout.NORTH);
        add(lienzoRadar, BorderLayout.CENTER);
        add(panelDerecho, BorderLayout.EAST);
    }

    private JCheckBox crearCheck(String texto, Color colorTexto, boolean seleccionado) {
        JCheckBox chk = new JCheckBox(texto, seleccionado);
        chk.setOpaque(false);
        chk.setFocusPainted(false);
        chk.setForeground(colorTexto);
        chk.setFont(new Font("Segoe UI", Font.BOLD, 11));
        chk.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return chk;
    }

    // =========================================================================
    // API PÚBLICA MVC (EN VIVO, CIERRE FINAL Y CARGA HISTÓRICA HU-08)
    // =========================================================================
    /**
     * Reinicia el diagrama de radar y el panel lateral para un nuevo ensayo.
     */
    public void prepararNuevoEnsayo(String destinoEtiqueta) {
        ejecutarEnEDT(() -> {
            this.destinoActual = (destinoEtiqueta != null && !destinoEtiqueta.isEmpty())
                    ? destinoEtiqueta : "Destino activo";

            lienzoRadar.reiniciar(destinoActual);
            lblTituloDestino.setText("AUDITORÍA SLA [" + destinoActual + "]");
            lblIndiceGlobal.setText("Evaluando...");
            lblIndiceGlobal.setForeground(COLOR_POLIGONO_SLA);
            lblCategoriaSla.setText("EN CURSO | Adquiriendo telemetría a 200 ms...");
            lblCategoriaSla.setForeground(COLOR_POLIGONO_SLA);
            lblResumenVeredicto.setText("QoS: EN CURSO [" + destinoActual + "]");
            lblResumenVeredicto.setForeground(COLOR_POLIGONO_SLA);
            lblDiagnosticoLateral.setText("<html><i>Proyectando huella preliminar conforme avanzan las fases Ping, Down y Up...</i></html>");

            cardThroughput.reiniciar();
            cardLatencia.reiniciar();
            cardJitter.reiniciar();
            cardPerdida.reiniciar();
        });
    }

    /**
     * Actualiza suavemente la huella polar durante las fases activas del
     * ensayo.
     */
    public void actualizarDiagnosticoEnVivo(ResultadoDiagnosticoQoS diagnosticoParcial, String etiquetaFase) {
        if (diagnosticoParcial == null) {
            return;
        }
        ejecutarEnEDT(() -> aplicarDiagnostico(diagnosticoParcial, etiquetaFase, true));
    }

    /**
     * Proyecta el diagnóstico consolidado oficial al cierre del ensayo
     * (RF-VIS-04).
     */
    public void mostrarDiagnosticoFinal(ResultadoDiagnosticoQoS diagnosticoFinal) {
        if (diagnosticoFinal == null) {
            return;
        }
        ejecutarEnEDT(() -> aplicarDiagnostico(diagnosticoFinal, "DIAGNÓSTICO FINAL", false));
    }

    /**
     * Reconstruye el radar a partir de un ensayo histórico recuperado de MySQL
     * (HU-08).
     */
    public void cargarDiagnosticoHistorico(String destinoHistorico, ResultadoDiagnosticoQoS diagnostico) {
        ejecutarEnEDT(() -> {
            this.destinoActual = (destinoHistorico != null && !destinoHistorico.isEmpty())
                    ? destinoHistorico : "Histórico";
            lblTituloDestino.setText("HISTÓRICO SLA [" + destinoActual + "]");
            if (diagnostico != null) {
                aplicarDiagnostico(diagnostico, "RECONSTRUCCIÓN HISTÓRICA", false);
            } else {
                lienzoRadar.reiniciar(destinoActual);
            }
        });
    }

    /**
     * Refleja una cancelación manual segura (RF-ADQ-05).
     */
    public void mostrarCancelado() {
        ejecutarEnEDT(() -> {
            lienzoRadar.marcarEstadoEspecial("ENSAYO CANCELADO (RF-ADQ-05)", COLOR_DEGRADADA);
            lblIndiceGlobal.setText("CANCELADO");
            lblIndiceGlobal.setForeground(COLOR_DEGRADADA);
            lblCategoriaSla.setText("Aborto manual seguro: huella incompleta");
            lblCategoriaSla.setForeground(COLOR_DEGRADADA);
            lblResumenVeredicto.setText("QoS: CANCELADO (RF-ADQ-05)");
            lblResumenVeredicto.setForeground(COLOR_DEGRADADA);
            lblDiagnosticoLateral.setText("<html><i>Ensayo interrumpido antes de consolidar todas las dimensiones de QoS.</i></html>");
        });
    }

    /**
     * Refleja un fallo de red o resolución DNS en el diagrama de radar.
     */
    public void mostrarErrorRed(String mensajeError) {
        ejecutarEnEDT(() -> {
            lienzoRadar.marcarEstadoEspecial("ERROR DE RED / DNS", COLOR_CRITICA);
            lblIndiceGlobal.setText("ERROR RED");
            lblIndiceGlobal.setForeground(COLOR_CRITICA);
            lblCategoriaSla.setText("SLA: NO DISPONIBLE");
            lblCategoriaSla.setForeground(COLOR_CRITICA);
            lblResumenVeredicto.setText("QoS: ERROR DE CONEXIÓN");
            lblResumenVeredicto.setForeground(COLOR_CRITICA);
            lblDiagnosticoLateral.setText("<html><font color='#f87171'>"
                    + escaparHtml(mensajeError != null ? mensajeError : "Fallo de conectividad.")
                    + "</font></html>");
        });
    }

    /**
     * Calcula el subíndice consolidado de Throughput [0..100] ponderando
     * Descarga (peso 0.20) y Subida (peso 0.15) según ClasificadorQoS.
     */
    public static double calcularPuntajeThroughputConsolidado(double puntajeDown, double puntajeUp) {
        double pesoTotal = ClasificadorQoS.PESO_DESCARGA + ClasificadorQoS.PESO_SUBIDA;
        double combinado = ((ClasificadorQoS.PESO_DESCARGA * puntajeDown)
                + (ClasificadorQoS.PESO_SUBIDA * puntajeUp)) / pesoTotal;
        return Math.min(100.0, Math.max(0.0, combinado));
    }

    public void setModoCincoEjes(boolean cincoEjes) {
        ejecutarEnEDT(() -> {
            chkDesglosarDownUp.setSelected(cincoEjes);
            lienzoRadar.setModoCincoEjes(cincoEjes);
        });
    }

    public boolean isModoCincoEjes() {
        return chkDesglosarDownUp.isSelected();
    }

    // =========================================================================
    // APLICACIÓN DE MÉTRICAS AL LIENZO POLAR Y TARJETAS LATERALES
    // =========================================================================
    private void aplicarDiagnostico(ResultadoDiagnosticoQoS d, String etiquetaEstado, boolean esPreliminar) {
        Color colorCat = obtenerColorCategoria(d.getCategoria());
        double scoreDown = d.getPuntajeDescarga();
        double scoreUp = d.getPuntajeSubida();
        double scoreThr = calcularPuntajeThroughputConsolidado(scoreDown, scoreUp);
        double scoreRtt = d.getPuntajeLatencia();
        double scoreJit = d.getPuntajeJitter();
        double scoreLoss = d.getPuntajePerdida();

        String subtituloLienzo = esPreliminar
                ? (etiquetaEstado + " (Preliminar)")
                : String.format(Locale.US, "%s — %s (%.1f/100) | SLA: %s",
                        destinoActual, d.getCalificacionTexto().toUpperCase(Locale.ROOT),
                        d.getIndiceGlobalQoS(), d.isCumpleSla() ? "CUMPLE" : "INCUMPLE");

        lienzoRadar.actualizarObjetivos(
                scoreDown, scoreUp, scoreRtt, scoreJit, scoreLoss,
                d.getDescargaMbps(), d.getSubidaMbps(),
                d.getRttPromedioMs(), d.getJitterMs(), d.getPerdidaPaquetesPct(),
                colorCat, subtituloLienzo
        );

        lblIndiceGlobal.setText(String.format(Locale.US, "%.1f / 100 pts", d.getIndiceGlobalQoS()));
        lblIndiceGlobal.setForeground(colorCat);

        String textoSla = d.isCumpleSla() ? "CUMPLE SLA" : "INCUMPLE SLA";
        lblCategoriaSla.setText(String.format(Locale.US, "%s | %s (%s)",
                d.getCalificacionTexto().toUpperCase(Locale.ROOT), textoSla, etiquetaEstado));
        lblCategoriaSla.setForeground(colorCat);

        lblResumenVeredicto.setText(String.format(Locale.US,
                "QoS: %s (%.1f/100) | Thr: %.0f | RTT: %.0f | Jit: %.0f | Loss: %.0f",
                d.getCalificacionTexto().toUpperCase(Locale.ROOT),
                d.getIndiceGlobalQoS(), scoreThr, scoreRtt, scoreJit, scoreLoss));
        lblResumenVeredicto.setForeground(colorCat);

        // Actualizar desglose lateral contra umbrales SLA
        cardThroughput.actualizar(
                String.format(Locale.US, "Down %.1f | Up %.1f Mbps", d.getDescargaMbps(), d.getSubidaMbps()),
                scoreThr,
                d.getDescargaMbps() >= umbralesRef.getDescargaBuenaMbps()
                && d.getSubidaMbps() >= umbralesRef.getSubidaBuenaMbps()
        );
        cardLatencia.actualizar(
                String.format(Locale.US, "%.2f ms", d.getRttPromedioMs()),
                scoreRtt,
                d.getRttPromedioMs() <= umbralesRef.getRttBuenoMs() && d.getPerdidaPaquetesPct() < 100.0
        );
        cardJitter.actualizar(
                String.format(Locale.US, "%.2f ms", d.getJitterMs()),
                scoreJit,
                d.getJitterMs() <= umbralesRef.getJitterBuenoMs() && d.getPerdidaPaquetesPct() < 100.0
        );
        cardPerdida.actualizar(
                String.format(Locale.US, "%.1f %%", d.getPerdidaPaquetesPct()),
                scoreLoss,
                d.getPerdidaPaquetesPct() <= umbralesRef.getPerdidaBuenaPct()
        );

        lblDiagnosticoLateral.setText("<html><b>Dictamen:</b> "
                + escaparHtml(d.getDiagnosticoTecnico()) + "</html>");
    }

    private Color obtenerColorCategoria(CategoriaQoS cat) {
        if (cat == null) {
            return COLOR_NEUTRO;
        }
        switch (cat) {
            case EXCELENTE:
                return COLOR_EXCELENTE;
            case BUENA:
                return COLOR_BUENA;
            case DEGRADADA:
                return COLOR_DEGRADADA;
            case CRITICA:
            default:
                return COLOR_CRITICA;
        }
    }

    private String escaparHtml(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void ejecutarEnEDT(Runnable accion) {
        if (SwingUtilities.isEventDispatchThread()) {
            accion.run();
        } else {
            SwingUtilities.invokeLater(accion);
        }
    }

    /**
     * Panel auxiliar Scrollable que ajusta su ancho al viewport y evita la
     * compresión vertical de las tarjetas SLA en pantallas de menor altura.
     */
    private static class PanelListaDesplazable extends JPanel implements Scrollable {

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 14;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(40, visibleRect.height - 16);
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

    // =========================================================================
    // LIENZO VECTORIAL DEL DIAGRAMA DE RADAR / POLAR (Graphics2D + 60 FPS)
    // =========================================================================
    private static class LienzoRadarPolar extends JPanel {

        private static final int INTERVALO_ANIM_MS = 16;
        private static final double FACTOR_SUAVIZADO = 0.18;
        private static final double EPSILON = 0.12;
        private static final int[] ANILLOS_ESCALA = {25, 50, 75, 100};

        // Márgenes verticales reservados para título/etiqueta Norte y etiqueta Sur/leyenda
        private static final double MARGEN_SUPERIOR_PX = 82.0;
        private static final double MARGEN_INFERIOR_PX = 74.0;

        // Puntajes objetivo y suavizados [0..100]
        private double objDown, objUp, objRtt, objJit, objLoss;
        private double curDown, curUp, curRtt, curJit, curLoss;

        // Valores físicos reales para mostrar en las etiquetas de los ejes
        private double realDown, realUp, realRtt, realJit, realLoss;

        private boolean hayDatos = false;
        private boolean mostrarPoligonoSla = true;
        private boolean mostrarAnilloOptimo = true;
        private boolean modoCincoEjes = false;

        private Color colorHuella = COLOR_NEUTRO;
        private String subtituloSuperior = "Esperando ensayo completo para proyectar huella QoS";
        private final Timer timerAnim;

        LienzoRadarPolar() {
            setBackground(COLOR_FONDO_EXTERIOR);
            setDoubleBuffered(true);
            setPreferredSize(new Dimension(560, 360));
            setMinimumSize(new Dimension(380, 290));

            this.timerAnim = new Timer(INTERVALO_ANIM_MS, e -> avanzarAnimacion());
            this.timerAnim.setCoalesce(true);
        }

        void setMostrarPoligonoSla(boolean mostrar) {
            this.mostrarPoligonoSla = mostrar;
            repaint();
        }

        void setMostrarAnilloOptimo(boolean mostrar) {
            this.mostrarAnilloOptimo = mostrar;
            repaint();
        }

        void setModoCincoEjes(boolean cincoEjes) {
            this.modoCincoEjes = cincoEjes;
            repaint();
        }

        void reiniciar(String destino) {
            this.hayDatos = false;
            this.objDown = this.objUp = this.objRtt = this.objJit = this.objLoss = 0.0;
            this.realDown = this.realUp = this.realRtt = this.realJit = this.realLoss = 0.0;
            this.colorHuella = COLOR_NEUTRO;
            this.subtituloSuperior = "Evaluando enlace [" + destino + "] frente a plantilla SLA...";
            iniciarAnimacionSiNecesario();
            repaint();
        }

        void marcarEstadoEspecial(String mensaje, Color color) {
            this.hayDatos = false;
            this.objDown = this.objUp = this.objRtt = this.objJit = this.objLoss = 0.0;
            this.colorHuella = (color != null) ? color : COLOR_NEUTRO;
            this.subtituloSuperior = mensaje;
            iniciarAnimacionSiNecesario();
            repaint();
        }

        void actualizarObjetivos(double sDown, double sUp, double sRtt, double sJit, double sLoss,
                double rDown, double rUp, double rRtt, double rJit, double rLoss,
                Color colorCategoria, String subtitulo) {
            this.hayDatos = true;
            this.objDown = acotar(sDown);
            this.objUp = acotar(sUp);
            this.objRtt = acotar(sRtt);
            this.objJit = acotar(sJit);
            this.objLoss = acotar(sLoss);

            this.realDown = rDown;
            this.realUp = rUp;
            this.realRtt = rRtt;
            this.realJit = rJit;
            this.realLoss = rLoss;

            this.colorHuella = (colorCategoria != null) ? colorCategoria : COLOR_POLIGONO_SLA;
            if (subtitulo != null) {
                this.subtituloSuperior = subtitulo;
            }
            iniciarAnimacionSiNecesario();
            repaint();
        }

        private double acotar(double v) {
            if (Double.isNaN(v) || Double.isInfinite(v)) {
                return 0.0;
            }
            return Math.min(100.0, Math.max(0.0, v));
        }

        private void iniciarAnimacionSiNecesario() {
            if (!timerAnim.isRunning()) {
                timerAnim.start();
            }
        }

        private void avanzarAnimacion() {
            double d1 = objDown - curDown;
            double d2 = objUp - curUp;
            double d3 = objRtt - curRtt;
            double d4 = objJit - curJit;
            double d5 = objLoss - curLoss;

            if (Math.abs(d1) < EPSILON && Math.abs(d2) < EPSILON
                    && Math.abs(d3) < EPSILON && Math.abs(d4) < EPSILON
                    && Math.abs(d5) < EPSILON) {
                curDown = objDown;
                curUp = objUp;
                curRtt = objRtt;
                curJit = objJit;
                curLoss = objLoss;
                timerAnim.stop();
            } else {
                curDown += d1 * FACTOR_SUAVIZADO;
                curUp += d2 * FACTOR_SUAVIZADO;
                curRtt += d3 * FACTOR_SUAVIZADO;
                curJit += d4 * FACTOR_SUAVIZADO;
                curLoss += d5 * FACTOR_SUAVIZADO;
            }
            repaint();
        }

        @Override
        public void removeNotify() {
            if (timerAnim.isRunning()) {
                timerAnim.stop();
            }
            super.removeNotify();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

                int w = getWidth();
                int h = getHeight();
                if (w < 120 || h < 120) {
                    return;
                }

                // 1. Título y subtítulo del diagrama
                Font fTit = new Font("Segoe UI", Font.BOLD, 13);
                g2.setFont(fTit);
                FontMetrics fmTit = g2.getFontMetrics();
                String titulo = modoCincoEjes
                        ? "Diagrama Radar QoS vs. Contrato SLA (5 Dimensiones Normalizadas 0-100)"
                        : "Diagrama Radar QoS vs. Contrato SLA (4 Dimensiones Normalizadas 0-100)";
                g2.setColor(COLOR_TEXTO_CLARO);
                g2.drawString(titulo, (float) ((w - fmTit.stringWidth(titulo)) / 2.0), 19.0f);

                Font fSub = new Font("Consolas", Font.BOLD, 11);
                g2.setFont(fSub);
                FontMetrics fmSub = g2.getFontMetrics();
                g2.setColor(hayDatos ? colorHuella : COLOR_TEXTO_SEC);
                g2.drawString(subtituloSuperior, (float) ((w - fmSub.stringWidth(subtituloSuperior)) / 2.0), 35.0f);

                // 2. Definir ejes activos (4 ejes oficiales de Tarea #29 o 5 ejes desglosados)
                int numEjes = modoCincoEjes ? 5 : 4;
                String[] nombresEjes;
                String[] detallesReales;
                double[] valoresEjes;

                if (modoCincoEjes) {
                    nombresEjes = new String[]{
                        "DESCARGA", "SUBIDA", "LATENCIA (RTT)", "JITTER", "PACKET LOSS"
                    };
                    detallesReales = hayDatos ? new String[]{
                        String.format(Locale.US, "%.1f Mbps (%.0f pts)", realDown, curDown),
                        String.format(Locale.US, "%.1f Mbps (%.0f pts)", realUp, curUp),
                        String.format(Locale.US, "%.1f ms (%.0f pts)", realRtt, curRtt),
                        String.format(Locale.US, "%.1f ms (%.0f pts)", realJit, curJit),
                        String.format(Locale.US, "%.1f%% (%.0f pts)", realLoss, curLoss)
                    } : new String[]{"-- Mbps", "-- Mbps", "-- ms", "-- ms", "-- %"};
                    valoresEjes = new double[]{curDown, curUp, curRtt, curJit, curLoss};
                } else {
                    double scoreThr = calcularPuntajeThroughputConsolidado(curDown, curUp);
                    nombresEjes = new String[]{
                        "THROUGHPUT", "LATENCIA (RTT)", "JITTER", "PACKET LOSS"
                    };
                    detallesReales = hayDatos ? new String[]{
                        String.format(Locale.US, "%.1f / %.1f Mbps (%.0f pts)", realDown, realUp, scoreThr),
                        String.format(Locale.US, "%.1f ms (%.0f pts)", realRtt, curRtt),
                        String.format(Locale.US, "%.1f ms (%.0f pts)", realJit, curJit),
                        String.format(Locale.US, "%.1f%% (%.0f pts)", realLoss, curLoss)
                    } : new String[]{"-- Mbps", "-- ms", "-- ms", "-- %"};
                    valoresEjes = new double[]{scoreThr, curRtt, curJit, curLoss};
                }

                // 3. Geometría centrada dentro de la banda vertical útil (sin cruzar leyenda ni subtítulo)
                double altoUtil = Math.max(120.0, h - MARGEN_SUPERIOR_PX - MARGEN_INFERIOR_PX);
                double radioMax = Math.min((w - 250.0) / 2.0, altoUtil / 2.0);
                radioMax = Math.max(58.0, radioMax);
                double cx = w / 2.0;
                double cy = MARGEN_SUPERIOR_PX + (altoUtil / 2.0);

                // 4. Polígonos concéntricos de malla (25, 50, 75, 100)
                dibujarMallaConcentricayRadios(g2, cx, cy, radioMax, numEjes);

                // 5. Polígono opcional de Meta Óptima (85 pts)
                if (mostrarAnilloOptimo) {
                    dibujarPoligonoReferencia(g2, cx, cy, radioMax, numEjes,
                            NIVEL_OBJETIVO_OPTIMO, COLOR_POLIGONO_OPTIMO, 18, new float[]{3.0f, 4.0f}, 1.4f);
                }

                // 6. Polígono de referencia del Contrato SLA (70 pts)
                if (mostrarPoligonoSla) {
                    dibujarPoligonoReferencia(g2, cx, cy, radioMax, numEjes,
                            NIVEL_POLIGONO_SLA, COLOR_POLIGONO_SLA, 34, new float[]{7.0f, 4.0f}, 2.1f);
                }

                // 7. Huella real medida del enlace
                dibujarHuellaReal(g2, cx, cy, radioMax, numEjes, valoresEjes);

                // 8. Etiquetas de los ejes con valor físico y puntaje normalizado
                dibujarEtiquetasEjes(g2, cx, cy, radioMax, numEjes, nombresEjes, detallesReales, valoresEjes);

                // 9. Leyenda inferior separada con margen limpio
                dibujarLeyendaInferior(g2, w, h);

            } finally {
                g2.dispose();
            }
        }

        private double anguloEjeRad(int indice, int totalEjes) {
            return -Math.PI / 2.0 + (2.0 * Math.PI * indice / totalEjes);
        }

        private void dibujarMallaConcentricayRadios(Graphics2D g2, double cx, double cy,
                double radioMax, int numEjes) {

            Font fEscala = new Font("Consolas", Font.PLAIN, 10);
            g2.setFont(fEscala);

            for (int nivel : ANILLOS_ESCALA) {
                double r = radioMax * (nivel / 100.0);
                Path2D anillo = construirPoligonoUniforme(cx, cy, r, numEjes);
                g2.setStroke(new BasicStroke(nivel == 100 ? 1.4f : 1.0f));
                g2.setColor(nivel == 100 ? new Color(71, 85, 105) : COLOR_GRILLA);
                g2.draw(anillo);

                g2.setColor(COLOR_TEXTO_SEC);
                g2.drawString(String.valueOf(nivel), (float) (cx + 5.0), (float) (cy - r + 4.0));
            }

            g2.setStroke(new BasicStroke(1.1f));
            g2.setColor(COLOR_GRILLA);
            for (int i = 0; i < numEjes; i++) {
                double ang = anguloEjeRad(i, numEjes);
                g2.draw(new Line2D.Double(
                        cx, cy,
                        cx + radioMax * Math.cos(ang),
                        cy + radioMax * Math.sin(ang)));
            }
        }

        private Path2D construirPoligonoUniforme(double cx, double cy, double radio, int numEjes) {
            Path2D p = new Path2D.Double();
            for (int i = 0; i < numEjes; i++) {
                double ang = anguloEjeRad(i, numEjes);
                double x = cx + radio * Math.cos(ang);
                double y = cy + radio * Math.sin(ang);
                if (i == 0) {
                    p.moveTo(x, y);
                } else {
                    p.lineTo(x, y);
                }
            }
            p.closePath();
            return p;
        }

        private void dibujarPoligonoReferencia(Graphics2D g2, double cx, double cy,
                double radioMax, int numEjes, double nivelPct,
                Color color, int alfaRelleno, float[] patronGuion, float grosor) {
            double r = radioMax * (nivelPct / 100.0);
            Path2D poli = construirPoligonoUniforme(cx, cy, r, numEjes);

            g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alfaRelleno));
            g2.fill(poli);

            g2.setStroke(new BasicStroke(
                    grosor, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10.0f, patronGuion, 0.0f));
            g2.setColor(color);
            g2.draw(poli);
        }

        private void dibujarHuellaReal(Graphics2D g2, double cx, double cy,
                double radioMax, int numEjes, double[] valores) {
            boolean algunValorPositivo = false;
            for (double v : valores) {
                if (v > 0.2) {
                    algunValorPositivo = true;
                    break;
                }
            }
            if (!algunValorPositivo && !hayDatos) {
                return;
            }

            Path2D huella = new Path2D.Double();
            double[] px = new double[numEjes];
            double[] py = new double[numEjes];

            for (int i = 0; i < numEjes; i++) {
                double ang = anguloEjeRad(i, numEjes);
                double r = radioMax * (Math.max(2.0, valores[i]) / 100.0);
                px[i] = cx + r * Math.cos(ang);
                py[i] = cy + r * Math.sin(ang);
                if (i == 0) {
                    huella.moveTo(px[i], py[i]);
                } else {
                    huella.lineTo(px[i], py[i]);
                }
            }
            huella.closePath();

            g2.setColor(new Color(
                    colorHuella.getRed(), colorHuella.getGreen(), colorHuella.getBlue(), 88));
            g2.fill(huella);

            g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(colorHuella);
            g2.draw(huella);

            for (int i = 0; i < numEjes; i++) {
                Color cVertice = (valores[i] >= NIVEL_POLIGONO_SLA) ? colorHuella : COLOR_CRITICA;
                double rDot = 5.0;
                g2.setColor(COLOR_FONDO_EXTERIOR);
                g2.fill(new Ellipse2D.Double(px[i] - (rDot + 1.5), py[i] - (rDot + 1.5),
                        (rDot + 1.5) * 2.0, (rDot + 1.5) * 2.0));
                g2.setColor(cVertice);
                g2.fill(new Ellipse2D.Double(px[i] - rDot, py[i] - rDot, rDot * 2.0, rDot * 2.0));
            }
        }

        private void dibujarEtiquetasEjes(Graphics2D g2, double cx, double cy, double radioMax,
                int numEjes, String[] nombres, String[] detalles, double[] valores) {

            Font fNombre = new Font("Segoe UI", Font.BOLD, 11);
            Font fDetalle = new Font("Consolas", Font.BOLD, 10);
            FontMetrics fmNom = g2.getFontMetrics(fNombre);
            FontMetrics fmDet = g2.getFontMetrics(fDetalle);

            for (int i = 0; i < numEjes; i++) {
                double ang = anguloEjeRad(i, numEjes);
                double cos = Math.cos(ang);
                double sin = Math.sin(ang);

                double vx = cx + radioMax * cos;
                double vy = cy + radioMax * sin;

                int wNom = fmNom.stringWidth(nombres[i]);
                int wDet = fmDet.stringWidth(detalles[i]);

                float xNom;
                float xDet;
                float yNom;

                if (Math.abs(cos) < 0.25) {
                    // Eje Norte o Sur: centrado horizontalmente y separado con precisión del vértice
                    xNom = (float) (vx - wNom / 2.0);
                    xDet = (float) (vx - wDet / 2.0);
                    if (sin < 0) {
                        // Norte: ambas líneas por encima del vértice
                        yNom = (float) (vy - 22.0);
                    } else {
                        // Sur: justo debajo del vértice, dejando >20 px libres sobre la leyenda
                        yNom = (float) (vy + 16.0);
                    }
                } else {
                    double offsetH = 16.0;
                    if (cos > 0) {
                        xNom = (float) (vx + offsetH);
                        xDet = (float) (vx + offsetH);
                    } else {
                        xNom = (float) (vx - offsetH - wNom);
                        xDet = (float) (vx - offsetH - wDet);
                    }
                    if (sin > 0.5) {
                        yNom = (float) (vy + 14.0);
                    } else if (sin < -0.5) {
                        yNom = (float) (vy - 10.0);
                    } else {
                        yNom = (float) (vy - 1.0);
                    }
                }
                float yDet = yNom + fmDet.getHeight();

                g2.setFont(fNombre);
                g2.setColor(COLOR_TEXTO_CLARO);
                g2.drawString(nombres[i], xNom, yNom);

                g2.setFont(fDetalle);
                Color colorDetalle = !hayDatos
                        ? COLOR_TEXTO_SEC
                        : (valores[i] >= NIVEL_POLIGONO_SLA ? COLOR_EXCELENTE : COLOR_CRITICA);
                g2.setColor(colorDetalle);
                g2.drawString(detalles[i], xDet, yDet);
            }
        }

        private void dibujarLeyendaInferior(Graphics2D g2, int w, int h) {
            Font fLey = new Font("Segoe UI", Font.BOLD, 10);
            g2.setFont(fLey);
            FontMetrics fm = g2.getFontMetrics();

            String item1 = "Huella Real Medida";
            String item2 = "Contrato SLA (70 pts)";
            String item3 = "Meta Óptima (85 pts)";

            int anchoTotal = 18 + fm.stringWidth(item1) + 22
                    + 18 + fm.stringWidth(item2) + 22
                    + 18 + fm.stringWidth(item3);

            int x = Math.max(12, (w - anchoTotal) / 2);
            int y = h - 10;

            // Item 1: Huella real
            g2.setColor(colorHuella);
            g2.fill(new RoundRectangle2D.Double(x, y - 9, 12, 10, 3, 3));
            g2.setColor(COLOR_TEXTO_CLARO);
            g2.drawString(item1, x + 16, y);
            x += 18 + fm.stringWidth(item1) + 22;

            // Item 2: Contrato SLA
            g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10.0f, new float[]{4.0f, 2.0f}, 0.0f));
            g2.setColor(COLOR_POLIGONO_SLA);
            g2.drawLine(x, y - 4, x + 13, y - 4);
            g2.setColor(COLOR_TEXTO_SEC);
            g2.drawString(item2, x + 17, y);
            x += 18 + fm.stringWidth(item2) + 22;

            // Item 3: Meta óptima
            g2.setColor(COLOR_POLIGONO_OPTIMO);
            g2.drawLine(x, y - 4, x + 13, y - 4);
            g2.setColor(COLOR_TEXTO_SEC);
            g2.drawString(item3, x + 17, y);
        }
    }

    // =========================================================================
    // TARJETA COMPACTA DE AUDITORÍA SLA POR DIMENSIÓN (PANEL DERECHO)
    // =========================================================================
    private static class TarjetaDimensionSLA extends JPanel {

        private final JLabel lblValorReal;
        private final JLabel lblPuntajeBadge;
        private final BarraNivelVectorial barraNivel;

        TarjetaDimensionSLA(String nombreDimension, String textoUmbralSla) {
            setLayout(new BorderLayout(4, 3));
            setBackground(COLOR_FONDO_EXTERIOR);
            setPreferredSize(new Dimension(320, 58));
            setMinimumSize(new Dimension(260, 56));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
            setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(COLOR_BORDE_TARJETA, 1, true),
                    new EmptyBorder(5, 8, 5, 8)
            ));

            JPanel filaSup = new JPanel(new BorderLayout());
            filaSup.setOpaque(false);

            JLabel lblNombre = new JLabel(nombreDimension);
            lblNombre.setFont(new Font("Segoe UI", Font.BOLD, 10));
            lblNombre.setForeground(COLOR_TEXTO_CLARO);

            lblPuntajeBadge = new JLabel("-- pts");
            lblPuntajeBadge.setFont(new Font("Consolas", Font.BOLD, 11));
            lblPuntajeBadge.setForeground(COLOR_TEXTO_SEC);

            filaSup.add(lblNombre, BorderLayout.WEST);
            filaSup.add(lblPuntajeBadge, BorderLayout.EAST);

            JPanel filaMed = new JPanel(new BorderLayout());
            filaMed.setOpaque(false);

            lblValorReal = new JLabel("Esperando medición...");
            lblValorReal.setFont(new Font("Consolas", Font.PLAIN, 11));
            lblValorReal.setForeground(COLOR_TEXTO_SEC);

            JLabel lblUmbral = new JLabel(textoUmbralSla);
            lblUmbral.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            lblUmbral.setForeground(COLOR_POLIGONO_SLA);

            filaMed.add(lblValorReal, BorderLayout.WEST);
            filaMed.add(lblUmbral, BorderLayout.EAST);

            barraNivel = new BarraNivelVectorial();

            add(filaSup, BorderLayout.NORTH);
            add(filaMed, BorderLayout.CENTER);
            add(barraNivel, BorderLayout.SOUTH);
        }

        void actualizar(String textoMedido, double puntajeCien, boolean cumpleDimension) {
            double pct = Math.min(100.0, Math.max(0.0, puntajeCien));
            Color c = colorPorPuntaje(pct, cumpleDimension);

            lblValorReal.setText(textoMedido);
            lblValorReal.setForeground(COLOR_TEXTO_CLARO);
            lblPuntajeBadge.setText(String.format(Locale.US, "%.0f pts [%s]",
                    pct, cumpleDimension ? "OK" : "SLA!"));
            lblPuntajeBadge.setForeground(c);
            barraNivel.setValor(pct, c);
        }

        void reiniciar() {
            lblValorReal.setText("Esperando medición...");
            lblValorReal.setForeground(COLOR_TEXTO_SEC);
            lblPuntajeBadge.setText("-- pts");
            lblPuntajeBadge.setForeground(COLOR_TEXTO_SEC);
            barraNivel.setValor(0.0, COLOR_NEUTRO);
        }

        private Color colorPorPuntaje(double pct, boolean cumple) {
            if (!cumple && pct < 45.0) {
                return COLOR_CRITICA;
            }
            if (!cumple) {
                return COLOR_DEGRADADA;
            }
            if (pct >= 85.0) {
                return COLOR_EXCELENTE;
            }
            return COLOR_BUENA;
        }
    }

    /**
     * Barra de puntaje vectorial (0..100) con marca vertical fija del umbral
     * SLA (70 pts).
     */
    private static class BarraNivelVectorial extends JPanel {

        private double valorPct = 0.0;
        private Color colorBarra = COLOR_NEUTRO;

        BarraNivelVectorial() {
            setOpaque(false);
            setPreferredSize(new Dimension(0, 9));
            setMinimumSize(new Dimension(0, 8));
        }

        void setValor(double valorPct, Color colorBarra) {
            this.valorPct = Math.min(100.0, Math.max(0.0, valorPct));
            this.colorBarra = (colorBarra != null) ? colorBarra : COLOR_NEUTRO;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                int y = 2;
                int bh = Math.max(4, h - 4);

                g2.setColor(COLOR_BORDE_TARJETA);
                g2.fill(new RoundRectangle2D.Double(0, y, w, bh, bh, bh));

                if (valorPct > 0.5) {
                    double bw = (w * valorPct) / 100.0;
                    g2.setColor(colorBarra);
                    g2.fill(new RoundRectangle2D.Double(0, y, bw, bh, bh, bh));
                }

                int xSla = (int) Math.round(w * (NIVEL_POLIGONO_SLA / 100.0));
                g2.setColor(COLOR_POLIGONO_SLA);
                g2.fillRect(xSla, 0, 2, h);
            } finally {
                g2.dispose();
            }
        }
    }

    // =========================================================================
    // PRUEBA VISUAL AISLADA DE TAREA #29 (Shift + F6 en NetBeans)
    // =========================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame marco = new JFrame("QA Visual Tarea #29 (HU-06) - Diagrama Radar/Polar QoS vs. SLA");
            marco.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            marco.setLayout(new BorderLayout(8, 8));
            marco.getContentPane().setBackground(new Color(241, 245, 249));

            PanelRadarQoS panelRadar = new PanelRadarQoS();
            marco.add(panelRadar, BorderLayout.CENTER);

            ClasificadorQoS clasificador = new ClasificadorQoS();

            JButton btnExc = crearBotonQA("► Fibra Óptima (Excelente)", new Color(21, 128, 61));
            JButton btnBue = crearBotonQA("► Banda Ancha (Buena)", new Color(29, 78, 216));
            JButton btnDeg = crearBotonQA("► Bufferbloat (Degradada)", new Color(217, 119, 6));
            JButton btnCri = crearBotonQA("► Microcortes (Crítica)", new Color(185, 28, 28));
            JButton btnRes = crearBotonQA("■ Reiniciar", new Color(71, 85, 105));

            btnExc.addActionListener(e -> {
                panelRadar.prepararNuevoEnsayo("127.0.0.1:80 [LAN / Fibra]");
                panelRadar.mostrarDiagnosticoFinal(
                        clasificador.evaluarCalidadEnlace(108.81, 53.87, 1.69, 0.36, 0.0));
            });
            btnBue.addActionListener(e -> {
                panelRadar.prepararNuevoEnsayo("speed.cloudflare.com:443 [WAN]");
                panelRadar.mostrarDiagnosticoFinal(
                        clasificador.evaluarCalidadEnlace(36.50, 14.80, 56.20, 14.50, 0.7));
            });
            btnDeg.addActionListener(e -> {
                panelRadar.prepararNuevoEnsayo("speed.cloudflare.com:443 [Congestión]");
                panelRadar.mostrarDiagnosticoFinal(
                        clasificador.evaluarCalidadEnlace(12.40, 4.80, 128.50, 38.20, 3.2));
            });
            btnCri.addActionListener(e -> {
                panelRadar.prepararNuevoEnsayo("10.255.255.1:81 [Enlace Crítico]");
                panelRadar.mostrarDiagnosticoFinal(
                        clasificador.evaluarCalidadEnlace(2.10, 0.60, 265.0, 68.40, 22.0));
            });
            btnRes.addActionListener(e -> panelRadar.prepararNuevoEnsayo("En espera"));

            JPanel barraSur = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
            barraSur.setOpaque(false);
            barraSur.add(btnExc);
            barraSur.add(btnBue);
            barraSur.add(btnDeg);
            barraSur.add(btnCri);
            barraSur.add(btnRes);
            marco.add(barraSur, BorderLayout.SOUTH);

            marco.setSize(1120, 580);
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
