package powerband.main;

import java.io.IOException;

import javax.swing.SwingUtilities;

import powerband.controlador.Controlador;
import powerband.controlador.FachadaControlador;
import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.sintetizadores.BandClient;
import powerband.ui.VentanaPrincipal;
import powerband.util.Configuraciones;
import powerband.util.Constantes;
import powerband.util.ConstantesNotas;

public class Main {

    public static void main(String[] args) throws Exception {
        instalarManejadorExcepciones();
        if (esDemostracionSintetizadores(args)) {
            ejecutarDemostracionSintetizadores(args);
            return;
        }
        activarDiagnosticoEntradaMicrofono();
        SwingUtilities.invokeLater(() -> {
            VentanaPrincipal ventana =
                    new VentanaPrincipal(crearFachada());
            ventana.setVisible(true);
        });
    }

    private static void activarDiagnosticoEntradaMicrofono() {
        System.setProperty(
                Constantes.PROPIEDAD_DIAGNOSTICO_ENTRADA_MICROFONO, "true");
    }

    static void instalarManejadorExcepciones() {
        Thread.UncaughtExceptionHandler anterior = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((hilo, fallo) -> {
            try {
                LoggerPowerBand.getInstance().registrar(Log.error(
                        "Excepción no capturada en el hilo " + hilo.getName(),
                        OrigenLog.MAIN, fallo));
            } catch (IllegalStateException falloLog) {
                fallo.addSuppressed(falloLog);
            }
            if (anterior != null) {
                anterior.uncaughtException(hilo, fallo);
            } else {
                System.err.println("Exception in thread \"" + hilo.getName() + "\"");
                fallo.printStackTrace(System.err);
            }
        });
    }

    static boolean esDemostracionSintetizadores(String[] args) {
        return args != null
                && args.length > 0
                && Constantes.ARGUMENTO_DEMO_SINTETIZADORES
                        .equalsIgnoreCase(args[0]);
    }

    static void ejecutarDemostracionSintetizadores(String[] args)
            throws IOException, InterruptedException {
        Configuraciones configuraciones = Configuraciones.getInstance();
        String host = args.length > 1
                ? args[1]
                : configuraciones.getHost();
        int puerto = args.length > 2
                ? Integer.parseInt(args[2])
                : configuraciones.getPuerto();

        try (BandClient cliente = new BandClient(host, puerto)) {
            System.out.println(
                    "Demostracion T-133 con scsynth en "
                            + host + ":" + puerto);

            cliente.playPiano(ConstantesNotas.DO3, 1500);
            esperarMilisegundos(1700);
            cliente.playPiano(ConstantesNotas.LA3, 1500, false);
            esperarMilisegundos(1700);
            cliente.playPiano(ConstantesNotas.FA3, 2000);
            esperarMilisegundos(2300);

            for (int nota : new int[] {
                    ConstantesNotas.DO2,
                    ConstantesNotas.SOL2,
                    ConstantesNotas.LA2,
                    ConstantesNotas.FA2}) {
                cliente.playBass(nota, 450);
                esperarMilisegundos(500);
            }

            cliente.noteOn(ConstantesNotas.DO4);
            esperarMilisegundos(1500);
            cliente.noteOn(ConstantesNotas.MI4,
                    new float[] {1f, 2.01f, 4f},
                    new float[] {1f, 0.6f, 0.3f});
            esperarMilisegundos(1500);
            cliente.noteOn(ConstantesNotas.SOL4,
                    new float[] {1f, 3f, 5f},
                    new float[] {1f, 0.4f, 0.2f});
            esperarMilisegundos(2000);

            cliente.noteOff(ConstantesNotas.DO4);
            cliente.noteOff(ConstantesNotas.MI4);
            cliente.allNotesOff();
            esperarMilisegundos(1000);

            System.out.println(
                    "Demostracion local completada. "
                            + "Escucha la salida de audio para validar T-133.");
        }
    }

    private static void esperarMilisegundos(long milisegundos)
            throws InterruptedException {
        Thread.sleep(milisegundos);
    }

    static FachadaControlador crearFachada() {
        return Controlador.getInstance();
    }
}
