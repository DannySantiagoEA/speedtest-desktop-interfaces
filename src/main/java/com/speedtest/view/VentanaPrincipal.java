package com.speedtest.view;

import com.speedtest.model.Usuario;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/**
 * Ventana principal del sistema SpeedTest Desktop. Aloja la barra de sesión
 * (HU-01) y un contenedor principal de módulos en pestañas: 1. Monitoreo en
 * Vivo e Instrumentación (HU-02 a HU-06): selector de servidor, tablero virtual
 * de instrumentación y graficación 2D/Scatter/Radar. 2. Historial de Pruebas y
 * Exportación CSV (HU-08 / Tarea #37): tabla interactiva con filtros,
 * ordenamiento y acciones sobre ensayos guardados.
 */
public class VentanaPrincipal extends JFrame {

    public static final int INDICE_TAB_MONITOREO = 0;
    public static final int INDICE_TAB_HISTORIAL = 1;

    private final Usuario operadorActivo;
    private JTabbedPane pestanasPrincipales;
    private PanelSeleccionServidor panelSeleccionServidor;
    private PanelMonitoreoQoS panelMonitoreoQoS;
    private PanelHistorialPruebas panelHistorialPruebas;

    public VentanaPrincipal(Usuario operadorActivo) {
        this.operadorActivo = operadorActivo;
        inicializarComponentes();
    }

    private void inicializarComponentes() {
        setTitle("SpeedTest Desktop - Panel de Control y Telemetría QoS");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1060, 680));
        setPreferredSize(new Dimension(1260, 780));
        getContentPane().setLayout(new BorderLayout());

        // 1. Barra superior institucional con datos de sesión (HU-01)
        JPanel barraSuperior = new JPanel(new BorderLayout());
        barraSuperior.setBackground(new Color(24, 43, 73));
        barraSuperior.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        JLabel lblSistema = new JLabel("SPEEDTEST DESKTOP | Monitoreo de Enlace e Instrumentación QoS");
        lblSistema.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblSistema.setForeground(Color.WHITE);

        JLabel lblOperador = new JLabel(
                "Operador Activo: " + operadorActivo.getNombreOperador()
                + " [" + operadorActivo.getRol() + "] | BD: Conectada (MySQL)"
        );
        lblOperador.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblOperador.setForeground(new Color(85, 239, 196));

        barraSuperior.add(lblSistema, BorderLayout.WEST);
        barraSuperior.add(lblOperador, BorderLayout.EAST);

        // 2. Módulo 1: Monitoreo en Vivo, Instrumentación y Gráficas (HU-02 a HU-06)
        JPanel contenedorMonitoreo = new JPanel(new BorderLayout());
        contenedorMonitoreo.setBackground(new Color(245, 247, 250));

        panelSeleccionServidor = new PanelSeleccionServidor();
        contenedorMonitoreo.add(panelSeleccionServidor, BorderLayout.NORTH);

        panelMonitoreoQoS = new PanelMonitoreoQoS();
        contenedorMonitoreo.add(panelMonitoreoQoS, BorderLayout.CENTER);

        // 3. Módulo 2: Historial Tabular Interactivo y Exportación CSV (HU-08 / Tarea #37)
        panelHistorialPruebas = new PanelHistorialPruebas();
        JPanel contenedorHistorial = new JPanel(new BorderLayout());
        contenedorHistorial.setBackground(new Color(245, 247, 250));
        contenedorHistorial.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        contenedorHistorial.add(panelHistorialPruebas, BorderLayout.CENTER);

        // 4. Pestañas principales de la aplicación
        pestanasPrincipales = new JTabbedPane();
        pestanasPrincipales.setFont(new Font("Segoe UI", Font.BOLD, 12));
        pestanasPrincipales.addTab("Monitoreo en Vivo e Instrumentación", contenedorMonitoreo);
        pestanasPrincipales.addTab("Historial de Pruebas y Exportación CSV (HU-08)", contenedorHistorial);

        getContentPane().add(barraSuperior, BorderLayout.NORTH);
        getContentPane().add(pestanasPrincipales, BorderLayout.CENTER);

        pack();
        setLocationRelativeTo(null);
    }

    public Usuario getOperadorActivo() {
        return operadorActivo;
    }

    public PanelSeleccionServidor getPanelSeleccionServidor() {
        return panelSeleccionServidor;
    }

    public PanelMonitoreoQoS getPanelMonitoreoQoS() {
        return panelMonitoreoQoS;
    }

    public PanelHistorialPruebas getPanelHistorialPruebas() {
        return panelHistorialPruebas;
    }

    public JTabbedPane getPestanasPrincipales() {
        return pestanasPrincipales;
    }

    /**
     * Cambia el foco hacia la pestaña de monitoreo y gráficas (útil tras
     * reconstruir un ensayo histórico en HU-08).
     */
    public void irAPestanaMonitoreo() {
        pestanasPrincipales.setSelectedIndex(INDICE_TAB_MONITOREO);
    }

    /**
     * Cambia el foco hacia la pestaña de historial tabular (HU-08).
     */
    public void irAPestanaHistorial() {
        pestanasPrincipales.setSelectedIndex(INDICE_TAB_HISTORIAL);
    }
}
