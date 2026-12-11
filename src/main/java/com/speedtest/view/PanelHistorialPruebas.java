package com.speedtest.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;

/**
 * Tarea #37 (HU-08 / RF-HIS-01, RF-HIS-02): Panel de historial tabular
 * interactivo basado en JTable, DefaultTableModel y TableRowSorter.
 *
 * Incluye: - Columnas tipadas: ID, Fecha/Hora, Host, Download, Upload, Ping,
 * Jitter, Packet Loss, Índice QoS, Calificación QoS y Notas del Operador. -
 * Controles de filtrado por rango de fechas (AAAA-MM-DD), categoría QoS y Host.
 * - Ordenamiento interactivo por cualquier columna y renderizador semafórico
 * QoS. - Botones de acción: "Ver Gráficas", "Editar Nota", "Eliminar" y
 * "Exportar CSV".
 */
public class PanelHistorialPruebas extends JPanel {

    // Índices públicos de columnas para acceso seguro desde controladores (MVC)
    public static final int COL_ID = 0;
    public static final int COL_FECHA_HORA = 1;
    public static final int COL_HOST = 2;
    public static final int COL_DOWNLOAD = 3;
    public static final int COL_UPLOAD = 4;
    public static final int COL_PING = 5;
    public static final int COL_JITTER = 6;
    public static final int COL_PACKET_LOSS = 7;
    public static final int COL_INDICE_QOS = 8;
    public static final int COL_CALIFICACION_QOS = 9;
    public static final int COL_NOTAS = 10;

    private static final String[] NOMBRES_COLUMNAS = {
        "ID",
        "Fecha / Hora",
        "Host / Destino",
        "Download (Mbps)",
        "Upload (Mbps)",
        "Ping (ms)",
        "Jitter (ms)",
        "Packet Loss (%)",
        "Índice QoS",
        "QoS (SLA)",
        "Notas del Operador"
    };

    // Paleta visual institucional y semafórica (coherente con HU-05 y HU-06)
    private static final Color COLOR_FONDO_PANEL = new Color(245, 247, 250);
    private static final Color COLOR_BORDE_NEUTRO = new Color(206, 212, 222);
    private static final Color COLOR_TEXTO_TITULO = new Color(30, 41, 59);
    private static final Color COLOR_TEXTO_SUB = new Color(100, 116, 139);

    private static final Color COLOR_CABECERA_TABLA_BG = new Color(24, 43, 73);
    private static final Color COLOR_FILA_PAR = Color.WHITE;
    private static final Color COLOR_FILA_IMPAR = new Color(248, 250, 252);
    private static final Color COLOR_SELECCION_BG = new Color(219, 234, 254);
    private static final Color COLOR_SELECCION_FG = new Color(15, 23, 42);

    private static final Color COLOR_VERDE = new Color(25, 135, 84);
    private static final Color COLOR_AZUL = new Color(13, 110, 253);
    private static final Color COLOR_NARANJA = new Color(217, 119, 6);
    private static final Color COLOR_ROJO = new Color(211, 47, 47);
    private static final Color COLOR_SLATE = new Color(44, 62, 80);
    private static final Color COLOR_TEAL = new Color(15, 118, 110);
    private static final Color COLOR_BOTON_INACTIVO_BG = new Color(222, 226, 230);
    private static final Color COLOR_BOTON_INACTIVO_FG = new Color(130, 138, 145);

    // Controles de filtrado superior
    private JTextField txtFechaDesde;
    private JTextField txtFechaHasta;
    private JComboBox<String> comboFiltroQoS;
    private JTextField txtFiltroHost;
    private JButton btnAplicarFiltros;
    private JButton btnLimpiarFiltros;
    private JButton btnRecargarBD;

    // Tabla principal, modelo tipado y clasificador/filtro
    private DefaultTableModel modeloTabla;
    private JTable tablaHistorial;
    private TableRowSorter<DefaultTableModel> ordenadorTabla;

    // Botones de acción exigidos por la Tarea #37
    private JButton btnVerGraficas;
    private JButton btnEditarNota;
    private JButton btnEliminar;
    private JButton btnExportarCsv;

    // Etiquetas de estado y resumen estadístico inferior
    private JLabel lblEstadoSeleccion;
    private JLabel lblResumenEstadistico;

    public PanelHistorialPruebas() {
        inicializarComponentes();
    }

    private void inicializarComponentes() {
        setLayout(new BorderLayout(8, 8));
        setBackground(COLOR_FONDO_PANEL);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        new LineBorder(new Color(180, 190, 205), 1, true),
                        " Gestión Histórica de Ensayos, Filtrado Multivariable y Exportación CSV (HU-08) ",
                        TitledBorder.LEFT,
                        TitledBorder.TOP,
                        new Font("Segoe UI", Font.BOLD, 13),
                        COLOR_TEXTO_TITULO
                ),
                new EmptyBorder(6, 10, 8, 10)
        ));

        // 1. PANEL SUPERIOR: Controles de filtrado por fecha, QoS y host
        JPanel panelFiltros = construirPanelFiltros();

        // 2. PANEL CENTRAL: JTable interactiva con ordenamiento y renderizadores
        JScrollPane scrollTabla = construirTablaHistorial();

        // 3. PANEL INFERIOR: Barra de acciones + barra de resumen estadístico
        JPanel panelInferior = construirPanelAccionesYResumen();

        add(panelFiltros, BorderLayout.NORTH);
        add(scrollTabla, BorderLayout.CENTER);
        add(panelInferior, BorderLayout.SOUTH);

        actualizarEstadoBotonesAccion();
        actualizarResumenEstadistico();
    }

    private JPanel construirPanelFiltros() {
        JPanel contenedor = new JPanel(new BorderLayout(8, 4));
        contenedor.setBackground(Color.WHITE);
        contenedor.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_NEUTRO, 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        JPanel filaFiltros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filaFiltros.setOpaque(false);

        JLabel lblDesde = crearEtiquetaCampo("Desde:");
        txtFechaDesde = crearCampoTexto(92, "Formato AAAA-MM-DD (ej. 2026-12-01)");

        JLabel lblHasta = crearEtiquetaCampo("Hasta:");
        txtFechaHasta = crearCampoTexto(92, "Formato AAAA-MM-DD (ej. 2026-12-16)");

        JLabel lblQos = crearEtiquetaCampo("QoS:");
        comboFiltroQoS = new JComboBox<>(new String[]{
            "Todas", "Excelente", "Buena", "Degradada", "Crítica"
        });
        comboFiltroQoS.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        comboFiltroQoS.setPreferredSize(new Dimension(108, 28));

        JLabel lblHost = crearEtiquetaCampo("Host / IP:");
        txtFiltroHost = crearCampoTexto(140, "Filtrar por servidor, IP o puerto (ej. cloudflare)");

        btnAplicarFiltros = new JButton("► Filtrar");
        estilizarBotonSolido(btnAplicarFiltros, COLOR_AZUL, new Dimension(95, 28), 11);

        btnLimpiarFiltros = new JButton("Limpiar");
        estilizarBotonSolido(btnLimpiarFiltros, COLOR_SLATE, new Dimension(80, 28), 11);

        btnRecargarBD = new JButton("Actualizar BD");
        estilizarBotonSolido(btnRecargarBD, COLOR_TEAL, new Dimension(115, 28), 11);

        filaFiltros.add(lblDesde);
        filaFiltros.add(txtFechaDesde);
        filaFiltros.add(lblHasta);
        filaFiltros.add(txtFechaHasta);
        filaFiltros.add(lblQos);
        filaFiltros.add(comboFiltroQoS);
        filaFiltros.add(lblHost);
        filaFiltros.add(txtFiltroHost);
        filaFiltros.add(btnAplicarFiltros);
        filaFiltros.add(btnLimpiarFiltros);
        filaFiltros.add(btnRecargarBD);

        JLabel lblAyuda = new JLabel(
                "Tip: Formato de fecha AAAA-MM-DD. Haga clic en cualquier encabezado de columna para ordenar ascendente o descendentemente.");
        lblAyuda.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        lblAyuda.setForeground(COLOR_TEXTO_SUB);

        contenedor.add(filaFiltros, BorderLayout.CENTER);
        contenedor.add(lblAyuda, BorderLayout.SOUTH);
        return contenedor;
    }

    private JScrollPane construirTablaHistorial() {
        modeloTabla = new DefaultTableModel(NOMBRES_COLUMNAS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                switch (columnIndex) {
                    case COL_ID:
                        return Integer.class;
                    case COL_DOWNLOAD:
                    case COL_UPLOAD:
                    case COL_PING:
                    case COL_JITTER:
                    case COL_PACKET_LOSS:
                    case COL_INDICE_QOS:
                        return Double.class;
                    default:
                        return String.class;
                }
            }
        };

        tablaHistorial = new JTable(modeloTabla);
        tablaHistorial.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        tablaHistorial.setRowHeight(28);
        tablaHistorial.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaHistorial.setShowGrid(true);
        tablaHistorial.setGridColor(new Color(226, 232, 240));
        tablaHistorial.setIntercellSpacing(new Dimension(1, 1));
        tablaHistorial.setFillsViewportHeight(true);
        tablaHistorial.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        tablaHistorial.getTableHeader().setReorderingAllowed(false);

        // Estilo de cabecera de tabla
        JTableHeader cabecera = tablaHistorial.getTableHeader();
        cabecera.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cabecera.setBackground(COLOR_CABECERA_TABLA_BG);
        cabecera.setForeground(Color.WHITE);
        cabecera.setPreferredSize(new Dimension(0, 32));
        cabecera.setDefaultRenderer(new RenderizadorCabeceraTabla());

        // Ordenador y filtrador nativo sobre columnas tipadas
        ordenadorTabla = new TableRowSorter<>(modeloTabla);
        tablaHistorial.setRowSorter(ordenadorTabla);

        // Anchos iniciales proporcionales
        TableColumnModel columnas = tablaHistorial.getColumnModel();
        columnas.getColumn(COL_ID).setPreferredWidth(48);
        columnas.getColumn(COL_ID).setMaxWidth(68);
        columnas.getColumn(COL_FECHA_HORA).setPreferredWidth(145);
        columnas.getColumn(COL_HOST).setPreferredWidth(190);
        columnas.getColumn(COL_DOWNLOAD).setPreferredWidth(105);
        columnas.getColumn(COL_UPLOAD).setPreferredWidth(95);
        columnas.getColumn(COL_PING).setPreferredWidth(80);
        columnas.getColumn(COL_JITTER).setPreferredWidth(80);
        columnas.getColumn(COL_PACKET_LOSS).setPreferredWidth(95);
        columnas.getColumn(COL_INDICE_QOS).setPreferredWidth(80);
        columnas.getColumn(COL_CALIFICACION_QOS).setPreferredWidth(100);
        columnas.getColumn(COL_NOTAS).setPreferredWidth(210);

        // Renderizadores personalizados por tipo de dato y semáforo QoS
        RenderizadorCeldaHistorial renderGeneral = new RenderizadorCeldaHistorial();
        for (int i = 0; i < modeloTabla.getColumnCount(); i++) {
            columnas.getColumn(i).setCellRenderer(renderGeneral);
        }

        // Habilitar/deshabilitar botones según selección activa
        tablaHistorial.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarEstadoBotonesAccion();
            }
        });

        // Doble clic sobre una fila dispara automáticamente el botón "Ver Gráficas"
        tablaHistorial.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tablaHistorial.getSelectedRow() >= 0 && btnVerGraficas.isEnabled()) {
                    btnVerGraficas.doClick();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(tablaHistorial);
        scroll.setBorder(new LineBorder(COLOR_BORDE_NEUTRO, 1, true));
        scroll.getViewport().setBackground(Color.WHITE);
        return scroll;
    }

    private JPanel construirPanelAccionesYResumen() {
        JPanel panelInferior = new JPanel(new BorderLayout(0, 6));
        panelInferior.setOpaque(false);

        // Barra de acciones principales (HU-08)
        JPanel barraAcciones = new JPanel(new BorderLayout(10, 0));
        barraAcciones.setBackground(Color.WHITE);
        barraAcciones.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_NEUTRO, 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        lblEstadoSeleccion = new JLabel("Seleccione un ensayo de la tabla para ver sus gráficas, editar notas o eliminarlo.");
        lblEstadoSeleccion.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblEstadoSeleccion.setForeground(COLOR_TEXTO_SUB);

        JPanel panelBotonesAccion = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panelBotonesAccion.setOpaque(false);

        btnVerGraficas = new JButton("► Ver Gráficas");
        estilizarBotonSolido(btnVerGraficas, COLOR_AZUL, new Dimension(135, 32), 12);

        btnEditarNota = new JButton("Editar Nota");
        estilizarBotonSolido(btnEditarNota, COLOR_SLATE, new Dimension(115, 32), 12);

        btnEliminar = new JButton("■ Eliminar");
        estilizarBotonSolido(btnEliminar, COLOR_ROJO, new Dimension(110, 32), 12);

        btnExportarCsv = new JButton("Exportar CSV");
        estilizarBotonSolido(btnExportarCsv, COLOR_VERDE, new Dimension(130, 32), 12);

        panelBotonesAccion.add(btnVerGraficas);
        panelBotonesAccion.add(btnEditarNota);
        panelBotonesAccion.add(btnEliminar);
        panelBotonesAccion.add(btnExportarCsv);

        barraAcciones.add(lblEstadoSeleccion, BorderLayout.CENTER);
        barraAcciones.add(panelBotonesAccion, BorderLayout.EAST);

        // Pie de estadísticas dinámicas sobre filas visibles
        JPanel barraResumen = new JPanel(new BorderLayout());
        barraResumen.setBackground(new Color(238, 242, 248));
        barraResumen.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_NEUTRO, 1, true),
                new EmptyBorder(5, 10, 5, 10)
        ));

        lblResumenEstadistico = new JLabel(
                "Registros visibles: 0 de 0  |  Prom. Down: 0.00 Mbps  |  Prom. Up: 0.00 Mbps  |  Prom. Ping: 0.00 ms");
        lblResumenEstadistico.setFont(new Font("Consolas", Font.BOLD, 11));
        lblResumenEstadistico.setForeground(COLOR_TEXTO_TITULO);

        barraResumen.add(lblResumenEstadistico, BorderLayout.WEST);

        panelInferior.add(barraAcciones, BorderLayout.NORTH);
        panelInferior.add(barraResumen, BorderLayout.SOUTH);
        return panelInferior;
    }

    private JLabel crearEtiquetaCampo(String texto) {
        JLabel lbl = new JLabel(texto);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lbl.setForeground(COLOR_TEXTO_TITULO);
        return lbl;
    }

    private JTextField crearCampoTexto(int anchoPx, String tooltip) {
        JTextField txt = new JTextField();
        txt.setFont(new Font("Consolas", Font.PLAIN, 12));
        txt.setPreferredSize(new Dimension(anchoPx, 28));
        txt.setToolTipText(tooltip);
        txt.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_BORDE_NEUTRO, 1, true),
                new EmptyBorder(2, 6, 2, 6)
        ));
        return txt;
    }

    /**
     * Regla Windows 11: garantiza botones de color sólido sin sobreescritura
     * del Look & Feel nativo.
     */
    private void estilizarBotonSolido(JButton boton, Color colorFondo, Dimension dimension, int tamFuente) {
        boton.setFont(new Font("Segoe UI", Font.BOLD, tamFuente));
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

    // =========================================================================
    // API PÚBLICA MVC: CARGA DE DATOS, FILTRADO, SELECCIÓN Y LISTENERS
    // =========================================================================
    /**
     * Vacía todas las filas del modelo tabular.
     */
    public void limpiarTabla() {
        modeloTabla.setRowCount(0);
        actualizarEstadoBotonesAccion();
        actualizarResumenEstadistico();
    }

    /**
     * Inserta un registro tipado en el DefaultTableModel.
     */
    public void agregarFilaHistorial(int idPrueba, String fechaHoraIso, String hostDestino,
            double downloadMbps, double uploadMbps, double pingMs,
            double jitterMs, double packetLossPct, double indiceQoS,
            String calificacionQoS, String notas) {
        modeloTabla.addRow(new Object[]{
            idPrueba,
            (fechaHoraIso != null) ? fechaHoraIso : "",
            (hostDestino != null) ? hostDestino : "",
            downloadMbps,
            uploadMbps,
            pingMs,
            jitterMs,
            packetLossPct,
            indiceQoS,
            (calificacionQoS != null) ? calificacionQoS : "Crítica",
            (notas != null) ? notas : ""
        });
    }

    /**
     * Refresca contadores, botones y resumen tras cargar un lote de filas.
     */
    public void finalizarCargaDatos() {
        actualizarEstadoBotonesAccion();
        actualizarResumenEstadistico();
    }

    /**
     * Aplica un filtro local combinado sobre TableRowSorter usando los valores
     * actuales de Fecha Desde, Fecha Hasta, Categoría QoS y Host/IP.
     *
     * @return true si el filtro se aplicó correctamente; false si alguna fecha
     * tiene formato inválido.
     */
    public boolean aplicarFiltrosLocales() {
        String desdeTxt = getFechaDesdeTexto();
        String hastaTxt = getFechaHastaTexto();
        String qosSel = getCategoriaQoSSeleccionada();
        String hostTxt = getFiltroHostTexto().toLowerCase(Locale.ROOT);

        final LocalDate fechaDesde;
        final LocalDate fechaHasta;
        try {
            fechaDesde = desdeTxt.isEmpty() ? null : LocalDate.parse(desdeTxt);
            fechaHasta = hastaTxt.isEmpty() ? null : LocalDate.parse(hastaTxt);
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Formato de fecha inválido. Utilice el formato AAAA-MM-DD (ejemplo: 2026-12-11).",
                    "Filtro de Fecha Inválido",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }

        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            JOptionPane.showMessageDialog(
                    this,
                    "La fecha 'Desde' no puede ser posterior a la fecha 'Hasta'.",
                    "Rango de Fechas Inválido",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }

        List<RowFilter<DefaultTableModel, Integer>> filtros = new ArrayList<>();

        // 1. Filtro por rango de fechas (extrae los primeros 10 caracteres AAAA-MM-DD)
        if (fechaDesde != null || fechaHasta != null) {
            filtros.add(new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                    String fechaStr = String.valueOf(entry.getValue(COL_FECHA_HORA)).trim();
                    if (fechaStr.length() < 10) {
                        return false;
                    }
                    try {
                        LocalDate fechaFila = LocalDate.parse(fechaStr.substring(0, 10));
                        if (fechaDesde != null && fechaFila.isBefore(fechaDesde)) {
                            return false;
                        }
                        if (fechaHasta != null && fechaFila.isAfter(fechaHasta)) {
                            return false;
                        }
                        return true;
                    } catch (DateTimeParseException e) {
                        return false;
                    }
                }
            });
        }

        // 2. Filtro por categoría QoS
        if (qosSel != null && !"Todas".equalsIgnoreCase(qosSel)) {
            final String qosNormalizado = normalizarAcentos(qosSel);
            filtros.add(new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                    String val = String.valueOf(entry.getValue(COL_CALIFICACION_QOS));
                    return normalizarAcentos(val).equals(qosNormalizado);
                }
            });
        }

        // 3. Filtro por Host / IP / Notas (subcadena insensible a mayúsculas)
        if (!hostTxt.isEmpty()) {
            filtros.add(new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                    String host = String.valueOf(entry.getValue(COL_HOST)).toLowerCase(Locale.ROOT);
                    String notas = String.valueOf(entry.getValue(COL_NOTAS)).toLowerCase(Locale.ROOT);
                    return host.contains(hostTxt) || notas.contains(hostTxt);
                }
            });
        }

        ordenadorTabla.setRowFilter(filtros.isEmpty() ? null : RowFilter.andFilter(filtros));
        actualizarEstadoBotonesAccion();
        actualizarResumenEstadistico();
        return true;
    }

    /**
     * Restablece todos los controles de filtrado y muestra todas las filas del
     * modelo.
     */
    public void limpiarControlesYFiltro() {
        txtFechaDesde.setText("");
        txtFechaHasta.setText("");
        comboFiltroQoS.setSelectedIndex(0);
        txtFiltroHost.setText("");
        ordenadorTabla.setRowFilter(null);
        actualizarEstadoBotonesAccion();
        actualizarResumenEstadistico();
    }

    /**
     * Actualiza la nota del registro actualmente seleccionado en el modelo
     * tabular.
     */
    public void actualizarNotaFilaSeleccionada(String nuevaNota) {
        int filaModelo = getFilaSeleccionadaEnModelo();
        if (filaModelo >= 0) {
            modeloTabla.setValueAt((nuevaNota != null) ? nuevaNota : "", filaModelo, COL_NOTAS);
        }
    }

    /**
     * Elimina del modelo la fila correspondiente al id_prueba indicado.
     */
    public void eliminarFilaPorId(int idPrueba) {
        for (int i = 0; i < modeloTabla.getRowCount(); i++) {
            Object val = modeloTabla.getValueAt(i, COL_ID);
            if (val instanceof Integer && ((Integer) val) == idPrueba) {
                modeloTabla.removeRow(i);
                break;
            }
        }
        actualizarEstadoBotonesAccion();
        actualizarResumenEstadistico();
    }

    /**
     * Bloquea o habilita controles mientras un SwingWorker ejecuta consultas
     * JDBC.
     */
    public void configurarEstadoCarga(boolean cargando, String mensajeEstado) {
        txtFechaDesde.setEnabled(!cargando);
        txtFechaHasta.setEnabled(!cargando);
        comboFiltroQoS.setEnabled(!cargando);
        txtFiltroHost.setEnabled(!cargando);
        aplicarAparienciaEstadoBoton(btnAplicarFiltros, !cargando, COLOR_AZUL);
        aplicarAparienciaEstadoBoton(btnLimpiarFiltros, !cargando, COLOR_SLATE);
        aplicarAparienciaEstadoBoton(btnRecargarBD, !cargando, COLOR_TEAL);

        if (cargando) {
            aplicarAparienciaEstadoBoton(btnVerGraficas, false, COLOR_AZUL);
            aplicarAparienciaEstadoBoton(btnEditarNota, false, COLOR_SLATE);
            aplicarAparienciaEstadoBoton(btnEliminar, false, COLOR_ROJO);
            aplicarAparienciaEstadoBoton(btnExportarCsv, false, COLOR_VERDE);
            if (mensajeEstado != null) {
                lblEstadoSeleccion.setText(mensajeEstado);
                lblEstadoSeleccion.setForeground(COLOR_AZUL);
            }
        } else {
            actualizarEstadoBotonesAccion();
        }
    }

    // --- Getters de filtros y selección segura (con convertRowIndexToModel) ---
    public String getFechaDesdeTexto() {
        return txtFechaDesde.getText().trim();
    }

    public String getFechaHastaTexto() {
        return txtFechaHasta.getText().trim();
    }

    public String getCategoriaQoSSeleccionada() {
        Object sel = comboFiltroQoS.getSelectedItem();
        return (sel != null) ? sel.toString() : "Todas";
    }

    public String getFiltroHostTexto() {
        return txtFiltroHost.getText().trim();
    }

    public int getFilaSeleccionadaEnModelo() {
        int filaVista = tablaHistorial.getSelectedRow();
        if (filaVista < 0) {
            return -1;
        }
        return tablaHistorial.convertRowIndexToModel(filaVista);
    }

    public int getIdPruebaSeleccionada() {
        int filaModelo = getFilaSeleccionadaEnModelo();
        if (filaModelo < 0) {
            return -1;
        }
        Object val = modeloTabla.getValueAt(filaModelo, COL_ID);
        return (val instanceof Integer) ? (Integer) val : -1;
    }

    public String getHostSeleccionado() {
        int filaModelo = getFilaSeleccionadaEnModelo();
        return (filaModelo < 0) ? "" : String.valueOf(modeloTabla.getValueAt(filaModelo, COL_HOST));
    }

    public String getNotaSeleccionada() {
        int filaModelo = getFilaSeleccionadaEnModelo();
        return (filaModelo < 0) ? "" : String.valueOf(modeloTabla.getValueAt(filaModelo, COL_NOTAS));
    }

    /**
     * Retorna las filas actualmente visibles (respetando ordenamiento y filtros
     * activos) listas para exportación a CSV (HU-08 / RF-EXP-01).
     */
    public List<Object[]> obtenerFilasVisiblesParaExportar() {
        List<Object[]> filas = new ArrayList<>();
        int totalVisibles = tablaHistorial.getRowCount();
        int totalCols = modeloTabla.getColumnCount();
        for (int v = 0; v < totalVisibles; v++) {
            int m = tablaHistorial.convertRowIndexToModel(v);
            Object[] fila = new Object[totalCols];
            for (int c = 0; c < totalCols; c++) {
                fila[c] = modeloTabla.getValueAt(m, c);
            }
            filas.add(fila);
        }
        return filas;
    }

    public JTable getTablaHistorial() {
        return tablaHistorial;
    }

    public DefaultTableModel getModeloTabla() {
        return modeloTabla;
    }

    public TableRowSorter<DefaultTableModel> getOrdenadorTabla() {
        return ordenadorTabla;
    }

    // --- Registro de listeners para ControladorHistorial (MVC) ---
    public void addAplicarFiltrosListener(ActionListener listener) {
        btnAplicarFiltros.addActionListener(listener);
        txtFiltroHost.addActionListener(listener);
        txtFechaDesde.addActionListener(listener);
        txtFechaHasta.addActionListener(listener);
    }

    public void addLimpiarFiltrosListener(ActionListener listener) {
        btnLimpiarFiltros.addActionListener(listener);
    }

    public void addRecargarBDListener(ActionListener listener) {
        btnRecargarBD.addActionListener(listener);
    }

    public void addVerGraficasListener(ActionListener listener) {
        btnVerGraficas.addActionListener(listener);
    }

    public void addEditarNotaListener(ActionListener listener) {
        btnEditarNota.addActionListener(listener);
    }

    public void addEliminarListener(ActionListener listener) {
        btnEliminar.addActionListener(listener);
    }

    public void addExportarCsvListener(ActionListener listener) {
        btnExportarCsv.addActionListener(listener);
    }

    // =========================================================================
    // ACTUALIZACIÓN DE ESTADO DE BOTONES Y ESTADÍSTICAS DEL PIE
    // =========================================================================
    private void actualizarEstadoBotonesAccion() {
        int filaModelo = getFilaSeleccionadaEnModelo();
        boolean haySeleccion = (filaModelo >= 0);
        boolean hayVisibles = (tablaHistorial.getRowCount() > 0);

        aplicarAparienciaEstadoBoton(btnVerGraficas, haySeleccion, COLOR_AZUL);
        aplicarAparienciaEstadoBoton(btnEditarNota, haySeleccion, COLOR_SLATE);
        aplicarAparienciaEstadoBoton(btnEliminar, haySeleccion, COLOR_ROJO);
        aplicarAparienciaEstadoBoton(btnExportarCsv, hayVisibles, COLOR_VERDE);

        if (haySeleccion) {
            int id = getIdPruebaSeleccionada();
            String fecha = String.valueOf(modeloTabla.getValueAt(filaModelo, COL_FECHA_HORA));
            String host = String.valueOf(modeloTabla.getValueAt(filaModelo, COL_HOST));
            String qos = String.valueOf(modeloTabla.getValueAt(filaModelo, COL_CALIFICACION_QOS));
            lblEstadoSeleccion.setText(String.format(
                    "Seleccionado: Prueba #%d [%s] -> %s | QoS: %s (doble clic para Ver Gráficas)",
                    id, fecha, host, qos.toUpperCase(Locale.ROOT)));
            lblEstadoSeleccion.setForeground(COLOR_TEXTO_TITULO);
        } else {
            lblEstadoSeleccion.setText(
                    "Seleccione un ensayo de la tabla para ver sus gráficas, editar notas o eliminarlo.");
            lblEstadoSeleccion.setForeground(COLOR_TEXTO_SUB);
        }
    }

    private void actualizarResumenEstadistico() {
        int totalModelo = modeloTabla.getRowCount();
        int visibles = tablaHistorial.getRowCount();

        double sumaDown = 0.0;
        double sumaUp = 0.0;
        double sumaPing = 0.0;

        for (int v = 0; v < visibles; v++) {
            int m = tablaHistorial.convertRowIndexToModel(v);
            sumaDown += obtenerDoubleSeguro(modeloTabla.getValueAt(m, COL_DOWNLOAD));
            sumaUp += obtenerDoubleSeguro(modeloTabla.getValueAt(m, COL_UPLOAD));
            sumaPing += obtenerDoubleSeguro(modeloTabla.getValueAt(m, COL_PING));
        }

        double promDown = (visibles > 0) ? (sumaDown / visibles) : 0.0;
        double promUp = (visibles > 0) ? (sumaUp / visibles) : 0.0;
        double promPing = (visibles > 0) ? (sumaPing / visibles) : 0.0;

        lblResumenEstadistico.setText(String.format(Locale.US,
                "Registros visibles: %d de %d  |  Prom. Download: %.2f Mbps  |  Prom. Upload: %.2f Mbps  |  Prom. Ping: %.2f ms",
                visibles, totalModelo, promDown, promUp, promPing));
    }

    private double obtenerDoubleSeguro(Object valor) {
        if (valor instanceof Number) {
            return ((Number) valor).doubleValue();
        }
        return 0.0;
    }

    private static String normalizarAcentos(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.trim().toLowerCase(Locale.ROOT)
                .replace("á", "a").replace("é", "e")
                .replace("í", "i").replace("ó", "o").replace("ú", "u");
    }

    // =========================================================================
    // RENDERIZADORES VISUALES DE CABECERA Y CELDAS (SEMÁFORO QoS + ZEBRA)
    // =========================================================================
    private static class RenderizadorCabeceraTabla extends DefaultTableCellRenderer {

        RenderizadorCabeceraTabla() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(true);
            setBackground(COLOR_CABECERA_TABLA_BG);
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 1, new Color(45, 68, 105)),
                    new EmptyBorder(4, 6, 4, 6)
            ));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setBackground(COLOR_CABECERA_TABLA_BG);
            setForeground(Color.WHITE);
            return this;
        }
    }

    private static class RenderizadorCeldaHistorial extends DefaultTableCellRenderer {

        private static final Font FUENTE_TEXTO = new Font("Segoe UI", Font.PLAIN, 12);
        private static final Font FUENTE_NUMEROS = new Font("Consolas", Font.PLAIN, 12);
        private static final Font FUENTE_QOS = new Font("Segoe UI", Font.BOLD, 11);

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {

            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setBorder(new EmptyBorder(2, 8, 2, 8));

            int colModelo = table.convertColumnIndexToModel(column);

            // 1. Formato y alineación según columna
            if (colModelo == COL_ID) {
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(FUENTE_NUMEROS);
                setText((value instanceof Number) ? ("#" + ((Number) value).intValue()) : "");
            } else if (colModelo == COL_FECHA_HORA) {
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(FUENTE_NUMEROS);
            } else if (colModelo == COL_DOWNLOAD || colModelo == COL_UPLOAD
                    || colModelo == COL_PING || colModelo == COL_JITTER) {
                setHorizontalAlignment(SwingConstants.RIGHT);
                setFont(FUENTE_NUMEROS);
                setText((value instanceof Number)
                        ? String.format(Locale.US, "%.2f", ((Number) value).doubleValue()) : "0.00");
            } else if (colModelo == COL_PACKET_LOSS) {
                setHorizontalAlignment(SwingConstants.RIGHT);
                setFont(FUENTE_NUMEROS);
                setText((value instanceof Number)
                        ? String.format(Locale.US, "%.1f %%", ((Number) value).doubleValue()) : "0.0 %");
            } else if (colModelo == COL_INDICE_QOS) {
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(FUENTE_NUMEROS);
                setText((value instanceof Number)
                        ? String.format(Locale.US, "%.1f", ((Number) value).doubleValue()) : "0.0");
            } else if (colModelo == COL_CALIFICACION_QOS) {
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(FUENTE_QOS);
                String texto = (value != null) ? value.toString().toUpperCase(Locale.ROOT) : "";
                setText(texto);
            } else {
                setHorizontalAlignment(SwingConstants.LEFT);
                setFont(FUENTE_TEXTO);
            }

            // 2. Colores de fondo (selección, semáforo QoS o zebra striping)
            if (isSelected) {
                setBackground(COLOR_SELECCION_BG);
                setForeground(COLOR_SELECCION_FG);
            } else {
                setBackground((row % 2 == 0) ? COLOR_FILA_PAR : COLOR_FILA_IMPAR);
                setForeground(COLOR_TEXTO_TITULO);
            }

            // 3. Resaltado semafórico específico para la columna de QoS (SLA)
            if (colModelo == COL_CALIFICACION_QOS && value != null) {
                String norm = normalizarAcentos(value.toString());
                if ("excelente".equals(norm)) {
                    setForeground(COLOR_VERDE);
                    if (!isSelected) {
                        setBackground(new Color(236, 253, 245));
                    }
                } else if ("buena".equals(norm)) {
                    setForeground(COLOR_AZUL);
                    if (!isSelected) {
                        setBackground(new Color(239, 246, 255));
                    }
                } else if ("degradada".equals(norm)) {
                    setForeground(COLOR_NARANJA);
                    if (!isSelected) {
                        setBackground(new Color(255, 251, 235));
                    }
                } else {
                    setForeground(COLOR_ROJO);
                    if (!isSelected) {
                        setBackground(new Color(254, 242, 242));
                    }
                }
            }

            return this;
        }
    }

    // =========================================================================
    // PRUEBA VISUAL E INTERACTIVA AISLADA DE TAREA #37 (Shift + F6 en NetBeans)
    // =========================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame marco = new JFrame("QA Visual Tarea #37 (HU-08) - PanelHistorialPruebas (JTable + Filtros + Ordenamiento)");
            marco.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            marco.setLayout(new BorderLayout());
            marco.getContentPane().setBackground(COLOR_FONDO_PANEL);

            PanelHistorialPruebas panel = new PanelHistorialPruebas();
            cargarDatosDemostracionQA(panel);

            // Enlaces locales de prueba para validar todos los controles de Tarea #37
            panel.addAplicarFiltrosListener(e -> panel.aplicarFiltrosLocales());
            panel.addLimpiarFiltrosListener(e -> panel.limpiarControlesYFiltro());
            panel.addRecargarBDListener(e -> {
                panel.limpiarControlesYFiltro();
                cargarDatosDemostracionQA(panel);
            });

            panel.addVerGraficasListener(e -> {
                int id = panel.getIdPruebaSeleccionada();
                JOptionPane.showMessageDialog(
                        marco,
                        "Acción [Ver Gráficas] disparada correctamente para la Prueba #" + id
                        + " (" + panel.getHostSeleccionado() + ").\n"
                        + "En la Tarea #38 se cargarán sus muestras de 200 ms desde MySQL.",
                        "QA Tarea #37 - Ver Gráficas",
                        JOptionPane.INFORMATION_MESSAGE
                );
            });

            panel.addEditarNotaListener(e -> {
                int id = panel.getIdPruebaSeleccionada();
                String actual = panel.getNotaSeleccionada();
                String nueva = (String) JOptionPane.showInputDialog(
                        marco,
                        "Editar nota del operador para Prueba #" + id + ":",
                        "QA Tarea #37 - Editar Nota",
                        JOptionPane.PLAIN_MESSAGE,
                        null,
                        null,
                        actual
                );
                if (nueva != null) {
                    panel.actualizarNotaFilaSeleccionada(nueva.trim());
                }
            });

            panel.addEliminarListener(e -> {
                int id = panel.getIdPruebaSeleccionada();
                int resp = JOptionPane.showConfirmDialog(
                        marco,
                        "¿Confirmar eliminación de la Prueba #" + id + " (" + panel.getHostSeleccionado() + ")?",
                        "QA Tarea #37 - Eliminar Registro",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (resp == JOptionPane.YES_OPTION) {
                    panel.eliminarFilaPorId(id);
                }
            });

            panel.addExportarCsvListener(e -> {
                int filasVisibles = panel.obtenerFilasVisiblesParaExportar().size();
                JOptionPane.showMessageDialog(
                        marco,
                        "Acción [Exportar CSV] lista con " + filasVisibles
                        + " registro(s) visible(s) respetando filtros y ordenamiento activos.",
                        "QA Tarea #37 - Exportar CSV",
                        JOptionPane.INFORMATION_MESSAGE
                );
            });

            marco.add(panel, BorderLayout.CENTER);
            marco.setSize(1220, 620);
            marco.setLocationRelativeTo(null);
            marco.setVisible(true);
        });
    }

    private static void cargarDatosDemostracionQA(PanelHistorialPruebas panel) {
        panel.limpiarTabla();
        panel.agregarFilaHistorial(14, "2026-12-11 16:45:12", "127.0.0.1:80", 108.45, 54.12, 1.18, 0.34, 0.0, 99.8, "Excelente", "Prueba LAN laboratorio EIEE");
        panel.agregarFilaHistorial(13, "2026-12-11 15:20:08", "speed.cloudflare.com:443", 86.20, 31.40, 22.40, 4.10, 0.0, 94.5, "Excelente", "Enlace fibra WAN estable");
        panel.agregarFilaHistorial(12, "2026-12-10 19:12:44", "speed.cloudflare.com:443", 38.60, 14.25, 56.80, 13.50, 0.7, 79.4, "Buena", "Hora pico residencial");
        panel.agregarFilaHistorial(11, "2026-12-10 11:05:30", "1.1.1.1:443", 26.10, 11.80, 68.20, 18.90, 1.3, 73.2, "Buena", "Sondeo DNS Cloudflare");
        panel.agregarFilaHistorial(10, "2026-12-09 21:33:19", "speed.cloudflare.com:443", 11.40, 4.65, 134.50, 41.20, 3.3, 54.8, "Degradada", "Congestión de salida / bufferbloat");
        panel.agregarFilaHistorial(9, "2026-12-08 14:18:02", "8.8.8.8:443", 4.42, 5.43, 162.45, 113.80, 0.0, 51.6, "Degradada", "Alta fluctuación en Wi-Fi");
        panel.agregarFilaHistorial(8, "2026-12-07 10:02:51", "10.255.255.1:81", 0.00, 0.00, 1000.00, 100.00, 100.0, 0.0, "Crítica", "Nodo inalcanzable (timeout 100%)");
        panel.agregarFilaHistorial(7, "2026-12-06 18:40:15", "127.0.0.1:80", 106.30, 51.29, 1.20, 0.36, 0.0, 99.8, "Excelente", "Validación ACID Sprint 2");
        panel.finalizarCargaDatos();
    }
}
