package com.speedtest.view;

import com.speedtest.model.MuestraTelemetria;
import com.speedtest.network.ClasificadorQoS;
import com.speedtest.network.ClasificadorQoS.CategoriaQoS;
import com.speedtest.network.ClasificadorQoS.ResultadoDiagnosticoQoS;
import com.speedtest.network.MedidorQoS.ResumenQoS;
import com.speedtest.network.MotorDescargaWorker.ResumenDescarga;
import com.speedtest.network.MotorSubidaWorker.ResumenSubida;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

/**
 * Tarea #24 (HU-05 / RF-GUI-04): Panel modular de tarjetas de resultados
 * finales consolidados con separación explícita entre: - Insignia semafórica
 * destacada de QoS (Excelente, Buena, Degradada o Crítica) + SLA. - Bloque de
 * Transporte: Download sostenido (Mbps) y Upload sostenido (Mbps). - Bloque de
 * Calidad de Canal: Ping medio (ms), Jitter total (ms) y Packet Loss (%).
 */
public class PanelResultadosConsolidados extends JPanel {

    // Paleta semafórica oficial
    private static final Color COLOR_FONDO_CONTENEDOR = new Color(245, 247, 250);
    private static final Color COLOR_TARJETA_FONDO = Color.WHITE;
    private static final Color COLOR_BORDE_NEUTRO = new Color(210, 216, 224);
    private static final Color COLOR_TEXTO_TITULO = new Color(30, 41, 59);
    private static final Color COLOR_TEXTO_SUB = new Color(100, 116, 139);

    private static final Color COLOR_BLOQUE_TRANSPORTE_HDR = new Color(30, 58, 138);
    private static final Color COLOR_BLOQUE_TRANSPORTE_BG = new Color(239, 246, 255);
    private static final Color COLOR_BLOQUE_CALIDAD_HDR = new Color(15, 118, 110);
    private static final Color COLOR_BLOQUE_CALIDAD_BG = new Color(240, 253, 250);

    private static final Color COLOR_EXCELENTE = new Color(21, 128, 61);
    private static final Color COLOR_EXCELENTE_BG = new Color(240, 253, 244);
    private static final Color COLOR_BUENA = new Color(29, 78, 216);
    private static final Color COLOR_BUENA_BG = new Color(239, 246, 255);
    private static final Color COLOR_DEGRADADA = new Color(217, 119, 6);
    private static final Color COLOR_DEGRADADA_BG = new Color(255, 251, 235);
    private static final Color COLOR_CRITICA = new Color(185, 28, 28);
    private static final Color COLOR_CRITICA_BG = new Color(254, 242, 242);
    private static final Color COLOR_NEUTRO = new Color(71, 85, 105);
    private static final Color COLOR_NEUTRO_BG = new Color(248, 250, 252);

    // Banner superior con insignia semafórica destacada de QoS
    private JPanel panelBannerQoS;
    private InsigniaSemaforicaQoS insigniaQoS;
    private JLabel lblIndiceSlaResumen;
    private JLabel lblDiagnosticoResumen;

    // Bloque de Transporte (Download y Upload)
    private JPanel cardDownload;
    private JLabel lblValorDownload;
    private JLabel lblDetalleDownload;

    private JPanel cardUpload;
    private JLabel lblValorUpload;
    private JLabel lblDetalleUpload;

    // Bloque de Calidad de Canal (Ping medio, Jitter total, Packet Loss %)
    private JPanel cardPing;
    private JLabel lblValorPing;
    private JLabel lblDetallePing;

    private JPanel cardJitter;
    private JLabel lblValorJitter;
    private JLabel lblDetalleJitter;

    private JPanel cardPerdida;
    private JLabel lblValorPerdida;
    private JLabel lblDetallePerdida;

    public PanelResultadosConsolidados() {
        inicializarComponentes();
    }

    private void inicializarComponentes() {
        setLayout(new BorderLayout(0, 6));
        setOpaque(false);

        // =====================================================================
        // 1. BANNER DE VEREDICTO CONSOLIDADADO E INSIGNIA SEMAFÓRICA DE QoS
        // =====================================================================
        panelBannerQoS = new JPanel(new BorderLayout(12, 0));
        panelBannerQoS.setBackground(COLOR_NEUTRO_BG);
        panelBannerQoS.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_NEUTRO, 2, true),
                new EmptyBorder(6, 12, 6, 12)
        ));

        JPanel ladoIzquierdoBanner = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        ladoIzquierdoBanner.setOpaque(false);

        JLabel lblEtiquetaVeredicto = new JLabel("VEREDICTO FINAL QoS:");
        lblEtiquetaVeredicto.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblEtiquetaVeredicto.setForeground(COLOR_TEXTO_SUB);

        insigniaQoS = new InsigniaSemaforicaQoS();

        lblIndiceSlaResumen = new JLabel("Índice: -- / 100  |  SLA: PENDIENTE");
        lblIndiceSlaResumen.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblIndiceSlaResumen.setForeground(COLOR_TEXTO_TITULO);

        ladoIzquierdoBanner.add(lblEtiquetaVeredicto);
        ladoIzquierdoBanner.add(insigniaQoS);
        ladoIzquierdoBanner.add(lblIndiceSlaResumen);

        lblDiagnosticoResumen = new JLabel("Ejecute un ensayo para consolidar el diagnóstico del enlace.", SwingConstants.RIGHT);
        lblDiagnosticoResumen.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblDiagnosticoResumen.setForeground(COLOR_TEXTO_SUB);

        panelBannerQoS.add(ladoIzquierdoBanner, BorderLayout.WEST);
        panelBannerQoS.add(lblDiagnosticoResumen, BorderLayout.CENTER);

        // =====================================================================
        // 2. BLOQUES CONSOLIDADOS: TRANSPORTE (2 cards) + CALIDAD (3 cards)
        // =====================================================================
        JPanel panelBloques = new JPanel(new GridBagLayout());
        panelBloques.setOpaque(false);

        // 2.1 Bloque de Transporte (Download + Upload)
        lblValorDownload = crearLabelValor("0.00 Mbps");
        lblDetalleDownload = crearLabelDetalle("Pico: 0.00 Mbps | Recibido: 0.00 MB");
        cardDownload = construirTarjetaMetrica("DOWNLOAD (DESCARGA)", lblValorDownload, lblDetalleDownload);

        lblValorUpload = crearLabelValor("0.00 Mbps");
        lblDetalleUpload = crearLabelDetalle("Pico: 0.00 Mbps | Enviado: 0.00 MB");
        cardUpload = construirTarjetaMetrica("UPLOAD (SUBIDA)", lblValorUpload, lblDetalleUpload);

        JPanel gridTransporte = new JPanel(new GridLayout(1, 2, 8, 0));
        gridTransporte.setOpaque(false);
        gridTransporte.add(cardDownload);
        gridTransporte.add(cardUpload);

        JPanel bloqueTransporte = construirContenedorBloque(
                "BLOQUE DE TRANSPORTE (THROUGHPUT)",
                COLOR_BLOQUE_TRANSPORTE_HDR,
                COLOR_BLOQUE_TRANSPORTE_BG,
                gridTransporte
        );

        // 2.2 Bloque de Calidad (Ping medio, Jitter total, Packet Loss %)
        lblValorPing = crearLabelValor("0.00 ms");
        lblDetallePing = crearLabelDetalle("Mín: 0.00 ms | Máx: 0.00 ms");
        cardPing = construirTarjetaMetrica("PING MEDIO (RTT)", lblValorPing, lblDetallePing);

        lblValorJitter = crearLabelValor("0.00 ms");
        lblDetalleJitter = crearLabelDetalle("Último |ΔRTT|: 0.00 ms");
        cardJitter = construirTarjetaMetrica("JITTER TOTAL", lblValorJitter, lblDetalleJitter);

        lblValorPerdida = crearLabelValor("0.0 %");
        lblDetallePerdida = crearLabelDetalle("Env: 0 | Rec: 0 | Perd: 0");
        cardPerdida = construirTarjetaMetrica("PACKET LOSS (%)", lblValorPerdida, lblDetallePerdida);

        JPanel gridCalidad = new JPanel(new GridLayout(1, 3, 8, 0));
        gridCalidad.setOpaque(false);
        gridCalidad.add(cardPing);
        gridCalidad.add(cardJitter);
        gridCalidad.add(cardPerdida);

        JPanel bloqueCalidad = construirContenedorBloque(
                "BLOQUE DE CALIDAD DE CANAL (QoS)",
                COLOR_BLOQUE_CALIDAD_HDR,
                COLOR_BLOQUE_CALIDAD_BG,
                gridCalidad
        );

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 0, 8);
        panelBloques.add(bloqueTransporte, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.58;
        gbc.insets = new Insets(0, 0, 0, 0);
        panelBloques.add(bloqueCalidad, gbc);

        add(panelBannerQoS, BorderLayout.NORTH);
        add(panelBloques, BorderLayout.CENTER);
    }

    private JPanel construirContenedorBloque(String tituloBloque, Color colorCabecera,
            Color colorFondoSuave, JPanel contenidoTarjetas) {
        JPanel contenedor = new JPanel(new BorderLayout(0, 5));
        contenedor.setBackground(colorFondoSuave);
        contenedor.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(
                        colorCabecera.getRed(), colorCabecera.getGreen(), colorCabecera.getBlue(), 75), 1, true),
                new EmptyBorder(5, 7, 7, 7)
        ));

        JLabel lblEncabezado = new JLabel("● " + tituloBloque);
        lblEncabezado.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblEncabezado.setForeground(colorCabecera);

        contenedor.add(lblEncabezado, BorderLayout.NORTH);
        contenedor.add(contenidoTarjetas, BorderLayout.CENTER);
        return contenedor;
    }

    private JLabel crearLabelValor(String textoInicial) {
        JLabel lbl = new JLabel(textoInicial, SwingConstants.CENTER);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lbl.setForeground(COLOR_TEXTO_TITULO);
        return lbl;
    }

    private JLabel crearLabelDetalle(String textoInicial) {
        JLabel lbl = new JLabel(textoInicial, SwingConstants.CENTER);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        lbl.setForeground(COLOR_TEXTO_SUB);
        return lbl;
    }

    private JPanel construirTarjetaMetrica(String titulo, JLabel lblValor, JLabel lblDetalle) {
        JPanel card = new JPanel(new BorderLayout(2, 2));
        card.setBackground(COLOR_TARJETA_FONDO);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_NEUTRO, 2, true),
                new EmptyBorder(5, 6, 5, 6)
        ));

        JLabel lblTit = new JLabel(titulo, SwingConstants.CENTER);
        lblTit.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblTit.setForeground(COLOR_TEXTO_SUB);

        card.add(lblTit, BorderLayout.NORTH);
        card.add(lblValor, BorderLayout.CENTER);
        card.add(lblDetalle, BorderLayout.SOUTH);
        return card;
    }

    // =========================================================================
    // API PÚBLICA DE ACTUALIZACIÓN EN TIEMPO REAL Y CONSOLIDACIÓN FINAL
    // =========================================================================
    /**
     * Reinicia las 5 tarjetas y fija la insignia en modo MIDIENDO al iniciar un
     * ensayo.
     */
    public void prepararParaNuevoEnsayo() {
        restablecerTarjeta(cardDownload, lblValorDownload, "0.00 Mbps",
                lblDetalleDownload, "Pico: 0.00 Mbps | Recibido: 0.00 MB");
        restablecerTarjeta(cardUpload, lblValorUpload, "0.00 Mbps",
                lblDetalleUpload, "Pico: 0.00 Mbps | Enviado: 0.00 MB");
        restablecerTarjeta(cardPing, lblValorPing, "0.00 ms",
                lblDetallePing, "Mín: 0.00 ms | Máx: 0.00 ms");
        restablecerTarjeta(cardJitter, lblValorJitter, "0.00 ms",
                lblDetalleJitter, "Último |ΔRTT|: 0.00 ms");
        restablecerTarjeta(cardPerdida, lblValorPerdida, "0.0 %",
                lblDetallePerdida, "Env: 0 | Rec: 0 | Perd: 0");

        actualizarBanner("MIDIENDO...", COLOR_BUENA, COLOR_BUENA_BG,
                "Índice: Evaluando...  |  SLA: En curso",
                "Fase 1/3: Adquiriendo Latencia, Jitter y Pérdida de Paquetes...");
    }

    /**
     * Reinicia el panel al estado neutro inicial (sin ensayo ejecutado).
     */
    public void reiniciarEstadoInicial() {
        restablecerTarjeta(cardDownload, lblValorDownload, "0.00 Mbps",
                lblDetalleDownload, "Pico: 0.00 Mbps | Recibido: 0.00 MB");
        restablecerTarjeta(cardUpload, lblValorUpload, "0.00 Mbps",
                lblDetalleUpload, "Pico: 0.00 Mbps | Enviado: 0.00 MB");
        restablecerTarjeta(cardPing, lblValorPing, "0.00 ms",
                lblDetallePing, "Mín: 0.00 ms | Máx: 0.00 ms");
        restablecerTarjeta(cardJitter, lblValorJitter, "0.00 ms",
                lblDetalleJitter, "Último |ΔRTT|: 0.00 ms");
        restablecerTarjeta(cardPerdida, lblValorPerdida, "0.0 %",
                lblDetallePerdida, "Env: 0 | Rec: 0 | Perd: 0");

        actualizarBanner("SIN EVALUAR", COLOR_NEUTRO, COLOR_NEUTRO_BG,
                "Índice: -- / 100  |  SLA: PENDIENTE",
                "Ejecute un ensayo para consolidar el diagnóstico del enlace.");
    }

    /**
     * Actualiza en vivo el Bloque de Calidad durante la Fase 1 (PING).
     */
    public void actualizarCalidadEnVivo(ResumenQoS resumen) {
        if (resumen == null) {
            return;
        }
        boolean sinRespuestaTotal = (resumen.getPaquetesRecibidos() == 0 && resumen.getPaquetesPerdidos() > 0);
        aplicarMetricasCalidad(
                resumen.getRttPromedioMs(),
                resumen.getRttMinimoMs(),
                resumen.getRttMaximoMs(),
                resumen.getJitterAcumuladoMs(),
                resumen.getJitterInstantaneoMs(),
                resumen.getPorcentajePerdida(),
                resumen.getPaquetesEnviados(),
                resumen.getPaquetesRecibidos(),
                resumen.getPaquetesPerdidos(),
                sinRespuestaTotal
        );
    }

    /**
     * Actualiza el texto de progreso del banner al cambiar de fase.
     */
    public void actualizarEstadoFaseBanner(String mensajeFase) {
        lblDiagnosticoResumen.setText(mensajeFase);
    }

    /**
     * Actualiza en vivo la tarjeta de Download durante la Fase 2.
     */
    public void actualizarDescargaEnVivo(MuestraTelemetria muestra, ResumenDescarga resumen) {
        if (resumen == null) {
            return;
        }
        double mb = resumen.getBytesTotalesRecibidos() / (1024.0 * 1024.0);
        double inst = (muestra != null) ? muestra.getVelocidadInstMbps() : resumen.getVelocidadPromedioMbps();
        aplicarMetricaDownload(
                resumen.getVelocidadPromedioMbps(),
                String.format(Locale.US, "Inst: %.2f | Pico: %.2f Mbps (%.2f MB)",
                        inst, resumen.getVelocidadMaximaMbps(), mb)
        );
    }

    /**
     * Actualiza en vivo la tarjeta de Upload durante la Fase 3.
     */
    public void actualizarSubidaEnVivo(MuestraTelemetria muestra, ResumenSubida resumen) {
        if (resumen == null) {
            return;
        }
        double mb = resumen.getBytesTotalesEnviados() / (1024.0 * 1024.0);
        double inst = (muestra != null) ? muestra.getVelocidadInstMbps() : resumen.getVelocidadPromedioMbps();
        aplicarMetricaUpload(
                resumen.getVelocidadPromedioMbps(),
                String.format(Locale.US, "Inst: %.2f | Pico: %.2f Mbps (%.2f MB)",
                        inst, resumen.getVelocidadMaximaMbps(), mb)
        );
    }

    /**
     * Consolida todas las tarjetas de Transporte y Calidad al concluir el
     * ensayo y vincula la insignia semafórica destacada según la categoría
     * final de QoS.
     */
    public void mostrarResultadosFinales(ResumenQoS resPing,
            ResumenDescarga resDown,
            ResumenSubida resUp,
            ResultadoDiagnosticoQoS diagnostico,
            boolean cancelado) {

        if (cancelado) {
            actualizarBanner("CANCELADO", COLOR_DEGRADADA, COLOR_DEGRADADA_BG,
                    "Índice: Interrumpido  |  SLA: ABORTADO (RF-ADQ-05)",
                    "Aborto manual seguro: descriptores cerrados sin persistencia incompleta.");
            return;
        }

        double downProm = (resDown != null) ? resDown.getVelocidadPromedioMbps() : 0.0;
        double downPico = (resDown != null) ? resDown.getVelocidadMaximaMbps() : 0.0;
        double downMb = (resDown != null) ? (resDown.getBytesTotalesRecibidos() / (1024.0 * 1024.0)) : 0.0;

        double upProm = (resUp != null) ? resUp.getVelocidadPromedioMbps() : 0.0;
        double upPico = (resUp != null) ? resUp.getVelocidadMaximaMbps() : 0.0;
        double upMb = (resUp != null) ? (resUp.getBytesTotalesEnviados() / (1024.0 * 1024.0)) : 0.0;

        double pingProm = (resPing != null) ? resPing.getRttPromedioMs() : 0.0;
        double pingMin = (resPing != null) ? resPing.getRttMinimoMs() : 0.0;
        double pingMax = (resPing != null) ? resPing.getRttMaximoMs() : 0.0;
        double jitterTotal = (resPing != null) ? resPing.getJitterAcumuladoMs() : 0.0;
        double jitterInst = (resPing != null) ? resPing.getJitterInstantaneoMs() : 0.0;
        double perdidaPct = (resPing != null) ? resPing.getPorcentajePerdida() : 100.0;
        int env = (resPing != null) ? resPing.getPaquetesEnviados() : 0;
        int rec = (resPing != null) ? resPing.getPaquetesRecibidos() : 0;
        int perd = (resPing != null) ? resPing.getPaquetesPerdidos() : 0;

        mostrarResultadosDirectos(
                downProm, downPico, downMb,
                upProm, upPico, upMb,
                pingProm, pingMin, pingMax,
                jitterTotal, jitterInst,
                perdidaPct, env, rec, perd,
                diagnostico
        );
    }

    /**
     * Sobrecarga directa para consolidar valores numéricos y diagnóstico QoS
     * (útil tanto en ejecución real como en reconstrucción histórica HU-08 y
     * QA).
     */
    public void mostrarResultadosDirectos(double downProm, double downPico, double downMb,
            double upProm, double upPico, double upMb,
            double pingProm, double pingMin, double pingMax,
            double jitterTotal, double jitterInst,
            double perdidaPct, int env, int rec, int perd,
            ResultadoDiagnosticoQoS diagnostico) {

        aplicarMetricaDownload(downProm,
                String.format(Locale.US, "Pico: %.2f Mbps | Recibido: %.2f MB", downPico, downMb));
        aplicarMetricaUpload(upProm,
                String.format(Locale.US, "Pico: %.2f Mbps | Enviado: %.2f MB", upPico, upMb));

        boolean sinRespuestaTotal = (env > 0 && rec == 0);
        aplicarMetricasCalidad(pingProm, pingMin, pingMax, jitterTotal, jitterInst,
                perdidaPct, env, rec, perd, sinRespuestaTotal);

        if (diagnostico != null) {
            CategoriaQoS cat = diagnostico.getCategoria();
            Color colorCat = obtenerColorCategoria(cat);
            Color fondoCat = obtenerFondoCategoria(cat);
            String textoInsignia = diagnostico.getCalificacionTexto().toUpperCase(Locale.ROOT);
            String textoIndiceSla = String.format(Locale.US, "Índice: %.1f / 100  |  SLA: %s",
                    diagnostico.getIndiceGlobalQoS(),
                    diagnostico.isCumpleSla() ? "CUMPLE" : "INCUMPLE");

            actualizarBanner(textoInsignia, colorCat, fondoCat,
                    textoIndiceSla, diagnostico.getDiagnosticoTecnico());
        }
    }

    /**
     * Refleja un error de red o resolución DNS en la insignia semafórica.
     */
    public void mostrarErrorRed(String mensajeError) {
        actualizarBanner("ERROR RED", COLOR_CRITICA, COLOR_CRITICA_BG,
                "Índice: -- / 100  |  SLA: NO DISPONIBLE",
                (mensajeError != null && !mensajeError.isEmpty())
                ? mensajeError : "No fue posible conectar con el servidor destino.");
    }

    // =========================================================================
    // MÉTODOS AUXILIARES DE ESTILO Y COLOR SEMAFÓRICO
    // =========================================================================
    private void aplicarMetricaDownload(double promMbps, String detalle) {
        lblValorDownload.setText(String.format(Locale.US, "%.2f Mbps", promMbps));
        lblDetalleDownload.setText(detalle);
        Color c = obtenerColorDirecto(promMbps, 50.0, 20.0, 5.0);
        lblValorDownload.setForeground(c);
        actualizarBordeTarjeta(cardDownload, c);
    }

    private void aplicarMetricaUpload(double promMbps, String detalle) {
        lblValorUpload.setText(String.format(Locale.US, "%.2f Mbps", promMbps));
        lblDetalleUpload.setText(detalle);
        Color c = obtenerColorDirecto(promMbps, 20.0, 10.0, 2.0);
        lblValorUpload.setForeground(c);
        actualizarBordeTarjeta(cardUpload, c);
    }

    private void aplicarMetricasCalidad(double pingProm, double pingMin, double pingMax,
            double jitterTotal, double jitterInst,
            double perdidaPct, int env, int rec, int perd, boolean sinRespuestaTotal) {

        lblValorPing.setText(sinRespuestaTotal ? "TIMEOUT" : String.format(Locale.US, "%.2f ms", pingProm));
        lblDetallePing.setText(String.format(Locale.US, "Mín: %.2f ms | Máx: %.2f ms", pingMin, pingMax));
        Color cPing = sinRespuestaTotal ? COLOR_CRITICA : obtenerColorInverso(pingProm, 40.0, 80.0, 150.0);
        lblValorPing.setForeground(cPing);
        actualizarBordeTarjeta(cardPing, cPing);

        lblValorJitter.setText(sinRespuestaTotal ? "N/A" : String.format(Locale.US, "%.2f ms", jitterTotal));
        lblDetalleJitter.setText(String.format(Locale.US, "Último |ΔRTT|: %.2f ms", jitterInst));
        Color cJit = sinRespuestaTotal ? COLOR_CRITICA : obtenerColorInverso(jitterTotal, 10.0, 25.0, 50.0);
        lblValorJitter.setForeground(cJit);
        actualizarBordeTarjeta(cardJitter, cJit);

        lblValorPerdida.setText(String.format(Locale.US, "%.1f %%", perdidaPct));
        lblDetallePerdida.setText(String.format("Env: %d | Rec: %d | Perd: %d", env, rec, perd));
        Color cLoss = obtenerColorInverso(perdidaPct, 0.5, 2.0, 5.0);
        lblValorPerdida.setForeground(cLoss);
        actualizarBordeTarjeta(cardPerdida, cLoss);
    }

    private void actualizarBanner(String textoInsignia, Color colorPrincipal, Color colorFondo,
            String textoIndiceSla, String diagnostico) {
        insigniaQoS.configurarEstado(textoInsignia, colorPrincipal);
        panelBannerQoS.setBackground(colorFondo);
        panelBannerQoS.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(colorPrincipal, 2, true),
                new EmptyBorder(6, 12, 6, 12)
        ));
        lblIndiceSlaResumen.setText(textoIndiceSla);
        lblIndiceSlaResumen.setForeground(colorPrincipal.darker());
        lblDiagnosticoResumen.setText(diagnostico);
        lblDiagnosticoResumen.setToolTipText(diagnostico);
    }

    private void restablecerTarjeta(JPanel tarjeta, JLabel lblValor, String valorIni,
            JLabel lblDetalle, String detalleIni) {
        lblValor.setText(valorIni);
        lblValor.setForeground(COLOR_TEXTO_TITULO);
        lblDetalle.setText(detalleIni);
        actualizarBordeTarjeta(tarjeta, COLOR_BORDE_NEUTRO);
    }

    private void actualizarBordeTarjeta(JPanel tarjeta, Color colorBorde) {
        tarjeta.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(colorBorde, 2, true),
                new EmptyBorder(5, 6, 5, 6)
        ));
    }

    private Color obtenerColorDirecto(double valor, double exc, double bueno, double deg) {
        if (valor >= exc) {
            return COLOR_EXCELENTE;
        }
        if (valor >= bueno) {
            return COLOR_BUENA;
        }
        if (valor >= deg) {
            return COLOR_DEGRADADA;
        }
        return COLOR_CRITICA;
    }

    private Color obtenerColorInverso(double valor, double exc, double bueno, double deg) {
        if (valor <= exc) {
            return COLOR_EXCELENTE;
        }
        if (valor <= bueno) {
            return COLOR_BUENA;
        }
        if (valor <= deg) {
            return COLOR_DEGRADADA;
        }
        return COLOR_CRITICA;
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

    private Color obtenerFondoCategoria(CategoriaQoS cat) {
        if (cat == null) {
            return COLOR_NEUTRO_BG;
        }
        switch (cat) {
            case EXCELENTE:
                return COLOR_EXCELENTE_BG;
            case BUENA:
                return COLOR_BUENA_BG;
            case DEGRADADA:
                return COLOR_DEGRADADA_BG;
            case CRITICA:
            default:
                return COLOR_CRITICA_BG;
        }
    }

    // =========================================================================
    // COMPONENTE INTERNO: INSIGNIA SEMAFÓRICA VECTORIAL DE QoS (Graphics2D)
    // =========================================================================
    private static class InsigniaSemaforicaQoS extends JPanel {

        private String texto = "SIN EVALUAR";
        private Color colorFondo = COLOR_NEUTRO;

        InsigniaSemaforicaQoS() {
            setOpaque(false);
            setPreferredSize(new Dimension(132, 26));
            setMinimumSize(new Dimension(120, 24));
        }

        void configurarEstado(String nuevoTexto, Color nuevoColor) {
            this.texto = (nuevoTexto != null) ? nuevoTexto : "SIN EVALUAR";
            this.colorFondo = (nuevoColor != null) ? nuevoColor : COLOR_NEUTRO;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

                int w = getWidth();
                int h = getHeight();
                RoundRectangle2D pill = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, h - 2, h - 2);

                g2.setColor(colorFondo);
                g2.fill(pill);
                g2.setStroke(new BasicStroke(1.2f));
                g2.setColor(colorFondo.darker());
                g2.draw(pill);

                // Punto semafórico blanco brillante a la izquierda
                double led = 7.0;
                double ledX = 11.0;
                double ledY = (h - led) / 2.0;
                g2.setColor(new Color(255, 255, 255, 235));
                g2.fill(new Ellipse2D.Double(ledX, ledY, led, led));

                // Texto de la categoría centrado en el espacio restante
                Font fuente = new Font("Segoe UI", Font.BOLD, 11);
                g2.setFont(fuente);
                FontMetrics fm = g2.getFontMetrics();
                double areaTextoX = ledX + led + 4.0;
                double areaTextoW = (w - areaTextoX) - 8.0;
                float tx = (float) (areaTextoX + Math.max(0.0, (areaTextoW - fm.stringWidth(texto)) / 2.0));
                float ty = (float) (((h - fm.getHeight()) / 2.0) + fm.getAscent());

                g2.setColor(Color.WHITE);
                g2.drawString(texto, tx, ty);
            } finally {
                g2.dispose();
            }
        }
    }

    // =========================================================================
    // PRUEBA VISUAL AISLADA DE TAREA #24 (Shift + F6 en NetBeans)
    // =========================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame marco = new JFrame("QA Visual Tarea #24 - PanelResultadosConsolidados (Bloques + Insignia QoS)");
            marco.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            marco.setLayout(new BorderLayout(10, 10));
            marco.getContentPane().setBackground(COLOR_FONDO_CONTENEDOR);

            PanelResultadosConsolidados panel = new PanelResultadosConsolidados();
            panel.setBorder(new EmptyBorder(14, 14, 6, 14));
            marco.add(panel, BorderLayout.CENTER);

            ClasificadorQoS clasificador = new ClasificadorQoS();

            JButton btnExc = crearBotonQA("► Excelente", COLOR_EXCELENTE);
            JButton btnBue = crearBotonQA("► Buena", COLOR_BUENA);
            JButton btnDeg = crearBotonQA("► Degradada", COLOR_DEGRADADA);
            JButton btnCri = crearBotonQA("► Crítica", COLOR_CRITICA);
            JButton btnCan = crearBotonQA("■ Cancelado", new Color(180, 83, 9));
            JButton btnRes = crearBotonQA("Reiniciar", COLOR_NEUTRO);

            btnExc.addActionListener(e -> panel.mostrarResultadosDirectos(
                    108.81, 114.20, 74.41, 53.87, 56.12, 35.98,
                    1.69, 0.88, 2.40, 0.36, 0.15, 0.0, 15, 15, 0,
                    clasificador.evaluarCalidadEnlace(108.81, 53.87, 1.69, 0.36, 0.0)));

            btnBue.addActionListener(e -> panel.mostrarResultadosDirectos(
                    38.40, 44.10, 28.60, 14.20, 16.50, 10.40,
                    54.30, 42.10, 68.90, 12.40, 8.70, 0.8, 15, 15, 0,
                    clasificador.evaluarCalidadEnlace(38.40, 14.20, 54.30, 12.40, 0.8)));

            btnDeg.addActionListener(e -> panel.mostrarResultadosDirectos(
                    11.50, 15.20, 8.40, 4.10, 5.20, 3.10,
                    118.40, 86.00, 164.20, 34.50, 28.10, 3.3, 15, 14, 1,
                    clasificador.evaluarCalidadEnlace(11.50, 4.10, 118.40, 34.50, 3.3)));

            btnCri.addActionListener(e -> panel.mostrarResultadosDirectos(
                    0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                    0.0, 0.0, 0.0, 0.0, 0.0, 100.0, 10, 0, 10,
                    clasificador.evaluarCalidadEnlace(0.0, 0.0, 999.0, 999.0, 100.0)));

            btnCan.addActionListener(e -> panel.mostrarResultadosFinales(null, null, null, null, true));
            btnRes.addActionListener(e -> panel.reiniciarEstadoInicial());

            JPanel barra = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
            barra.setOpaque(false);
            barra.add(btnExc);
            barra.add(btnBue);
            barra.add(btnDeg);
            barra.add(btnCri);
            barra.add(btnCan);
            barra.add(btnRes);
            marco.add(barra, BorderLayout.SOUTH);

            marco.setSize(1040, 260);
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
