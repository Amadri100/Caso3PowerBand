package powerband.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import powerband.controlador.EstadoControlador;
import powerband.controlador.FachadaControlador;
import powerband.controlador.ObservadorEstado;
import powerband.input.EstadoEntrada;
import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.sintetizadores.IdSintetizador;
import powerband.util.Constantes;

public final class PanelEspacioTrabajo extends JPanel {

    private static final Map<EstadoEntrada, Color> COLORES_ESTADO =
            Map.of(
                    EstadoEntrada.CONECTADA,
                    ConstantesGUI.COLOR_ESTADO_CONECTADO,
                    EstadoEntrada.CONECTANDO,
                    ConstantesGUI.COLOR_ESTADO_CONECTANDO,
                    EstadoEntrada.DESCONECTANDO,
                    ConstantesGUI.COLOR_ESTADO_ESPERA,
                    EstadoEntrada.DESCONECTADA, ConstantesGUI.COLOR_TEXTO_SECUNDARIO);

    private final FachadaControlador controlador;
    private final Map<String, JLabel> indicadores = new LinkedHashMap<>();
    private final JLabel estadoTableta = new JLabel(
            "Abre esta vista para detectar y usar la tableta.");
    private final JLabel estadoGrabacion = new JLabel("Grabación: Inactivo");
    private final JCheckBox silenciarMicrofono =
            new JCheckBox("Silenciar micrófono");
    private final JCheckBox modoDescubrimiento = new JCheckBox(
            "Descubrir tableta sin emitir sonido");
    private final Timer actualizadorEstados;
    private final Component superficieTableta;
    private SwingWorker<Integer, Void> consultaTableta;
    private boolean observadorRegistrado;
    private final ObservadorEstado observador = new ObservadorEstado() {
        @Override
        public void estadoCambiado(EstadoControlador estado) {
            SwingUtilities.invokeLater(() -> actualizarGrabacion(controlador.estadoActual()));
        }

        @Override
        public void errorNotificado(String mensaje, Throwable causa) {
        }
    };

    public PanelEspacioTrabajo(FachadaControlador controlador) {
        this.controlador = Objects.requireNonNull(
                controlador, "controlador");
        setLayout(new BorderLayout(
                ConstantesGUI.ESPACIADO_INICIO,
                ConstantesGUI.ESPACIADO_INICIO));
        setBackground(ConstantesGUI.COLOR_FONDO);
        setBorder(BorderFactory.createEmptyBorder(
                ConstantesGUI.MARGEN_MARCADOR_VERTICAL,
                ConstantesGUI.MARGEN_MARCADOR_HORIZONTAL,
                ConstantesGUI.MARGEN_MARCADOR_VERTICAL,
                ConstantesGUI.MARGEN_MARCADOR_HORIZONTAL));

        superficieTableta = controlador.superficieTableta();
        add(crearPanelEstados(), BorderLayout.WEST);
        add(crearPanelTableta(), BorderLayout.CENTER);

        silenciarMicrofono.setSelected(
                controlador.microfonoSilenciado());
        silenciarMicrofono.addActionListener(evento ->
                controlador.establecerMicrofonoSilenciado(
                        silenciarMicrofono.isSelected()));
        modoDescubrimiento.setSelected(
                controlador.modoDescubrimientoTableta());
        modoDescubrimiento.addActionListener(evento ->
                controlador.establecerModoDescubrimientoTableta(
                        modoDescubrimiento.isSelected()));
        botonActualizarTableta.addActionListener(
                evento -> detectarTabletas());

        actualizadorEstados = new Timer(
                ConstantesGUI.INTERVALO_ACTUALIZACION_ESTADOS_MS,
                evento -> actualizarEstados());
        actualizarEstados();
    }

    protected JLabel indicador(String instrumento) {
        return indicadores.get(instrumento);
    }

    protected JCheckBox controlSilencioMicrofono() {
        return silenciarMicrofono;
    }

    protected JCheckBox controlModoDescubrimiento() {
        return modoDescubrimiento;
    }

    protected JButton botonActualizarTableta() {
        return botonActualizarTableta;
    }

    protected JLabel estadoTableta() {
        return estadoTableta;
    }

    protected JLabel estadoGrabacion() {
        return estadoGrabacion;
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!observadorRegistrado) {
            controlador.registrarObservadorEstado(observador);
            observadorRegistrado = true;
        }
        actualizarGrabacion(controlador.estadoActual());
        actualizadorEstados.start();
    }

    @Override
    public void removeNotify() {
        actualizadorEstados.stop();
        if (observadorRegistrado) {
            controlador.retirarObservadorEstado(observador);
            observadorRegistrado = false;
        }
        if (consultaTableta != null && !consultaTableta.isDone()) {
            consultaTableta.cancel(true);
        }
        super.removeNotify();
    }

    private final JButton botonActualizarTableta =
            new JButton("Detectar tabletas");

    private JPanel crearPanelEstados() {
        JPanel panel = new JPanel(new BorderLayout(
                0, ConstantesGUI.ESPACIADO_TARJETAS));
        panel.setBackground(ConstantesGUI.COLOR_BLANCO);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ConstantesGUI.COLOR_BORDE),
                BorderFactory.createEmptyBorder(
                        ConstantesGUI.MARGEN_TARJETA_VERTICAL,
                        ConstantesGUI.MARGEN_TARJETA_HORIZONTAL,
                        ConstantesGUI.MARGEN_TARJETA_VERTICAL,
                        ConstantesGUI.MARGEN_TARJETA_HORIZONTAL)));
        panel.setPreferredSize(new java.awt.Dimension(
                ConstantesGUI.ANCHO_PANEL_ESTADOS, 0));

        JLabel titulo = new JLabel("ESTADO DE INSTRUMENTOS");
        titulo.setForeground(ConstantesGUI.COLOR_TEXTO);
        panel.add(titulo, BorderLayout.NORTH);

        JPanel lista = new JPanel(new GridLayout(0, 1,
                0, ConstantesGUI.ESPACIADO_TARJETAS));
        lista.setBackground(ConstantesGUI.COLOR_BLANCO);
        agregarIndicador(lista, Constantes.NOMBRE_MICROFONO, "Micrófono");
        agregarIndicador(lista, Constantes.NOMBRE_CONTROL, "Control");
        agregarIndicador(lista, Constantes.NOMBRE_TABLETA, "Tableta");

        JPanel controles = new JPanel(new GridLayout(0, 1));
        controles.setBackground(ConstantesGUI.COLOR_BLANCO);
        controles.add(estadoGrabacion);
        controles.add(silenciarMicrofono);
        panel.add(lista, BorderLayout.CENTER);
        panel.add(controles, BorderLayout.SOUTH);
        return panel;
    }

    private void actualizarGrabacion(EstadoControlador estado) {
        estadoGrabacion.setText(estado == EstadoControlador.GRABANDO
                ? "Grabación: Grabando" : "Grabación: Inactivo");
    }

    private JPanel crearPanelTableta() {
        JPanel panel = new JPanel(new BorderLayout(
                0, ConstantesGUI.ESPACIADO_TARJETAS));
        panel.setName("zona-escritura-tableta");
        panel.setBackground(ConstantesGUI.COLOR_BLANCO);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ConstantesGUI.COLOR_BORDE),
                BorderFactory.createEmptyBorder(
                        ConstantesGUI.MARGEN_TARJETA_VERTICAL,
                        ConstantesGUI.MARGEN_TARJETA_HORIZONTAL,
                        ConstantesGUI.MARGEN_TARJETA_VERTICAL,
                        ConstantesGUI.MARGEN_TARJETA_HORIZONTAL)));

        JLabel titulo = new JLabel("ZONA DE ESCRITURA DE TABLETA");
        titulo.setForeground(ConstantesGUI.COLOR_TEXTO);
        panel.add(titulo, BorderLayout.NORTH);

        if (superficieTableta != null) {
            superficieTableta.setPreferredSize(new java.awt.Dimension(
                    ConstantesGUI.ANCHO_SUPERFICIE_TABLETA,
                    ConstantesGUI.ALTO_SUPERFICIE_TABLETA));
            JPanel superficie = new JPanel(new BorderLayout());
            superficie.setBackground(ConstantesGUI.COLOR_BLANCO);
            superficie.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(
                            ConstantesGUI.COLOR_ACENTO, 2),
                    BorderFactory.createEmptyBorder(
                            ConstantesGUI.MARGEN_INTERIOR_BARRA_ESTADO,
                            ConstantesGUI.MARGEN_INTERIOR_BARRA_ESTADO,
                            ConstantesGUI.MARGEN_INTERIOR_BARRA_ESTADO,
                            ConstantesGUI.MARGEN_INTERIOR_BARRA_ESTADO)));
            superficie.add(superficieTableta, BorderLayout.CENTER);
            panel.add(superficie, BorderLayout.CENTER);
        } else {
            panel.add(new JLabel(
                    "La zona de escritura de tableta no está disponible."),
                    BorderLayout.CENTER);
        }

        JPanel controles = new JPanel(new FlowLayout(
                FlowLayout.LEFT, ConstantesGUI.ESPACIADO_TARJETAS, 0));
        controles.setBackground(ConstantesGUI.COLOR_BLANCO);
        controles.add(modoDescubrimiento);
        controles.add(botonActualizarTableta);
        controles.add(estadoTableta);
        panel.add(controles, BorderLayout.SOUTH);
        return panel;
    }

    private void agregarIndicador(
            JPanel lista, String instrumento, String etiqueta) {
        JLabel indicador = new JLabel(
                "● " + etiqueta + ": desconectado",
                SwingConstants.LEFT);
        indicador.setForeground(COLORES_ESTADO.get(
                EstadoEntrada.DESCONECTADA));
        indicadores.put(instrumento, indicador);
        lista.add(indicador);
    }

    private void actualizarEstados() {
        Map<String, EstadoEntrada> estados;
        Map<String, String> dispositivos;
        Map<String, IdSintetizador> sintetizadores;
        try {
            estados = controlador.estadosEntradas();
            dispositivos = controlador.dispositivoPorInstrumento();
            sintetizadores = controlador.sintetizadorPorInstrumento();
        } catch (RuntimeException fallo) {
            registrarError("No se pudieron consultar los estados", fallo);
            return;
        }
        for (Map.Entry<String, JLabel> elemento : indicadores.entrySet()) {
            EstadoEntrada estado = estados.getOrDefault(
                    elemento.getKey(), EstadoEntrada.DESCONECTADA);
            JLabel indicador = elemento.getValue();
            if (!dispositivos.containsKey(elemento.getKey())) {
                indicador.setText("● " + nombreInstrumento(elemento.getKey())
                        + ": sin dispositivo");
                indicador.setForeground(COLORES_ESTADO.get(
                        EstadoEntrada.DESCONECTADA));
                continue;
            }
            if (!sintetizadores.containsKey(elemento.getKey())) {
                indicador.setText("● " + nombreInstrumento(elemento.getKey())
                        + ": sin sintetizador");
                indicador.setForeground(ConstantesGUI.COLOR_ESTADO_ESPERA);
                continue;
            }
            indicador.setText("● " + nombreInstrumento(elemento.getKey())
                    + ": " + textoEstado(estado));
            indicador.setForeground(COLORES_ESTADO.get(estado));
        }
    }

    private void detectarTabletas() {
        if (consultaTableta != null && !consultaTableta.isDone()) {
            return;
        }
        botonActualizarTableta.setEnabled(false);
        estadoTableta.setText("Buscando tabletas...");
        consultaTableta = new SwingWorker<>() {
            @Override
            protected Integer doInBackground() {
                return controlador.listarDispositivos(
                        Constantes.NOMBRE_TABLETA).size();
            }

            @Override
            protected void done() {
                botonActualizarTableta.setEnabled(true);
                try {
                    int cantidad = get();
                    estadoTableta.setText(cantidad == 0
                            ? "No se detectaron tabletas."
                            : cantidad + " tableta(s) detectada(s).");
                } catch (InterruptedException fallo) {
                    Thread.currentThread().interrupt();
                    mostrarFalloDeteccion(fallo);
                } catch (ExecutionException fallo) {
                    mostrarFalloDeteccion(
                            fallo.getCause() == null
                                    ? fallo : fallo.getCause());
                }
            }
        };
        consultaTableta.execute();
    }

    private void mostrarFalloDeteccion(Throwable fallo) {
        estadoTableta.setText("No se pudieron detectar tabletas.");
        registrarError("Falló la detección de tabletas", fallo);
    }

    private static String nombreInstrumento(String instrumento) {
        return switch (instrumento) {
            case Constantes.NOMBRE_MICROFONO -> "Micrófono";
            case Constantes.NOMBRE_CONTROL -> "Control";
            case Constantes.NOMBRE_TABLETA -> "Tableta";
            default -> instrumento;
        };
    }

    private static String textoEstado(EstadoEntrada estado) {
        return switch (estado) {
            case CONECTADA -> "conectado";
            case CONECTANDO -> "conectando";
            case DESCONECTANDO -> "desconectando";
            case DESCONECTADA -> "desconectado";
        };
    }

    private static void registrarError(String mensaje, Throwable fallo) {
        LoggerPowerBand.getInstance().registrar(Log.error(
                mensaje + ": " + fallo, OrigenLog.UI, fallo));
    }
}
