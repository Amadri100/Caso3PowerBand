package powerband.sintetizadores;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import powerband.comandos.BusComandos;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.instrumentos.Control;
import powerband.util.AjusteAmplitudGatillos;
import powerband.util.Configuraciones;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BandClientTest {

    private final Configuraciones configuraciones =
            Configuraciones.getInstance();
    private String hostAnterior;
    private int puertoAnterior;
    private Object amplitudAnterior;

    @AfterEach
    void restaurarConfiguraciones() {
        if (hostAnterior != null) {
            configuraciones.setHost(hostAnterior);
            configuraciones.setPuerto(puertoAnterior);
        }
        if (amplitudAnterior != null) {
            configuraciones.setOpcion(
                    powerband.util.Constantes.OPCION_AMPLITUD_GENERAL,
                    amplitudAnterior);
        }
    }

    @Test
    void constructorPredeterminadoUsaConfiguracionesCompartidas()
            throws Exception {
        hostAnterior = configuraciones.getHost();
        puertoAnterior = configuraciones.getPuerto();

        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket receptor = new DatagramSocket(0, loopback)) {
            receptor.setSoTimeout(2000);
            configuraciones.setHost(loopback.getHostAddress());
            configuraciones.setPuerto(receptor.getLocalPort());

            try (BandClient cliente = new BandClient()) {
                cliente.playBass(36, 500);

                byte[] datos = new byte[512];
                DatagramPacket paquete = new DatagramPacket(datos, datos.length);
                receptor.receive(paquete);

                assertEquals("/s_new", leerCadenaOsc(paquete));
            }
        }
    }

    @Test
    void closePropagaErrorDeLiberacionDespuesDeCerrarElSocket()
            throws Exception {
        BandClient cliente = new BandClient("127.0.0.1", 1) {
            @Override
            public void allNotesOff() throws IOException {
                throw new IOException("fallo de cierre");
            }
        };

        assertThrows(IOException.class, cliente::close);
        cliente.close();
    }

    @Test
    void registraActualizaYLiberaUnaNotaSostenida() throws Exception {
        amplitudAnterior = configuraciones.getOpcion(
                powerband.util.Constantes.OPCION_AMPLITUD_GENERAL);
        configuraciones.setOpcion(
                powerband.util.Constantes.OPCION_AMPLITUD_GENERAL,
                0.5);

        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket receptor = new DatagramSocket(0, loopback);
             BandClient cliente =
                     new BandClient(loopback.getHostAddress(),
                             receptor.getLocalPort(), configuraciones)) {
            receptor.setSoTimeout(2000);

            cliente.startPiano(60, true);
            assertTrue(cliente.isPianoActive(60));
            cliente.setPianoNote(60, 64);
            assertFalse(cliente.isPianoActive(60));
            assertTrue(cliente.isPianoActive(64));
            cliente.stopPiano(64);
            assertFalse(cliente.isPianoActive(64));

            for (int indice = 0; indice < 3; indice++) {
                receptor.receive(new DatagramPacket(
                        new byte[512], 512));
            }
        }
    }

    @Test
    void aplicaElMismoAjusteDeGatillosAPianoBajoYOrgano()
            throws Exception {
        amplitudAnterior = configuraciones.getOpcion(
                powerband.util.Constantes.OPCION_AMPLITUD_GENERAL);
        configuraciones.setOpcion(
                powerband.util.Constantes.OPCION_AMPLITUD_GENERAL, 0.8);
        AjusteAmplitudGatillos ajuste = new AjusteAmplitudGatillos();

        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket receptor = new DatagramSocket(0, loopback);
             BandClient cliente = new BandClient(
                     loopback.getHostAddress(), receptor.getLocalPort(),
                     configuraciones, ajuste)) {
            receptor.setSoTimeout(2000);

            cliente.playPiano(60, 300, true, 0.8f);
            Map<String, Float> piano = leerControles(receptor);
            assertTrue(piano.containsKey("amp"), piano.toString());
            assertEquals(0.32f, piano.get("amp"), 0.0001f);

            ajuste.establecerPresion(true, 1.0);
            cliente.playBass(40, 300, 0.6f);
            assertEquals(0.48f,
                    leerControles(receptor).get("amp"), 0.0001f);

            ajuste.establecerPresion(false, 1.0);
            ajuste.establecerPresion(true, 0.0);
            cliente.noteOn(64,
                    new float[] {1.0f, 2.0f, 3.0f},
                    new float[] {0.8f, 0.6f, 0.4f});
            Map<String, Float> controles = leerControles(receptor);
            assertEquals(0.0f, controles.get("amp"), 0.0001f);
            assertEquals(0.8f, controles.get("a1"), 0.0001f);
            assertEquals(0.6f, controles.get("a2"), 0.0001f);
            assertEquals(0.4f, controles.get("a3"), 0.0001f);
        }
    }

    @Test
    void cambiaElVolumenDeUnaVozActivaAlMoverUnGatillo()
            throws Exception {
        amplitudAnterior = configuraciones.getOpcion(
                Constantes.OPCION_AMPLITUD_GENERAL);
        configuraciones.setOpcion(
                Constantes.OPCION_AMPLITUD_GENERAL, 0.8);
        AjusteAmplitudGatillos ajuste = new AjusteAmplitudGatillos();

        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket receptor = new DatagramSocket(0, loopback);
             BandClient cliente = new BandClient(
                     loopback.getHostAddress(), receptor.getLocalPort(),
                     configuraciones, ajuste)) {
            receptor.setSoTimeout(2000);
            Control control = new Control(
                    new PianoSintetizador(cliente),
                    new BusComandos(),
                    ajuste);
            try {
                control.procesarEvento(new EventoControl(
                        "control:test", "control:button0",
                        TipoComponenteControl.BOTON, 1.0, true, false));
                assertEquals(0.4f,
                        leerControles(receptor).get("amp"), 0.0001f);

                control.procesarEvento(new EventoControl(
                        "control:test", Constantes.ID_GATILLO_DERECHO,
                        TipoComponenteControl.GATILLO, 1.0, true, true));

                assertTrue(leerControles(receptor).isEmpty());
                assertEquals(0.8f,
                        leerControles(receptor).get("amp"), 0.0001f);
            } finally {
                control.restablecerAFabrica();
            }
        }
    }

    private static Map<String, Float> leerControles(
            DatagramSocket receptor) throws IOException {
        byte[] datos = new byte[1024];
        DatagramPacket paquete = new DatagramPacket(datos, datos.length);
        receptor.receive(paquete);
        return controlesOsc(paquete);
    }

    private static Map<String, Float> controlesOsc(DatagramPacket paquete) {
        byte[] datos = paquete.getData();
        int posicion = avanzarCadenaOsc(datos, paquete.getOffset());
        String tipos = cadenaOsc(datos, posicion);
        posicion = avanzarCadenaOsc(datos, posicion);
        Map<String, Float> controles = new HashMap<>();
        String controlPendiente = null;
        for (int indice = 1; indice < tipos.length(); indice++) {
            char tipo = tipos.charAt(indice);
            if (tipo == 's') {
                String valor = cadenaOsc(datos, posicion);
                posicion = avanzarCadenaOsc(datos, posicion);
                controlPendiente = valor;
            } else if (tipo == 'f') {
                float valor = Float.intBitsToFloat(leerEntero(datos, posicion));
                posicion += Integer.BYTES;
                if (controlPendiente != null) {
                    controles.put(controlPendiente, valor);
                    controlPendiente = null;
                }
            } else if (tipo == 'i') {
                posicion += Integer.BYTES;
                controlPendiente = null;
            }
        }
        return controles;
    }

    private static String cadenaOsc(byte[] datos, int inicio) {
        int fin = inicio;
        while (fin < datos.length && datos[fin] != 0) {
            fin++;
        }
        return new String(datos, inicio, fin - inicio,
                StandardCharsets.US_ASCII);
    }

    private static int avanzarCadenaOsc(byte[] datos, int inicio) {
        int fin = inicio;
        while (fin < datos.length && datos[fin] != 0) {
            fin++;
        }
        return (fin + 4) & ~3;
    }

    private static int leerEntero(byte[] datos, int inicio) {
        return (datos[inicio] & 0xff) << 24
                | (datos[inicio + 1] & 0xff) << 16
                | (datos[inicio + 2] & 0xff) << 8
                | datos[inicio + 3] & 0xff;
    }

    private static String leerCadenaOsc(DatagramPacket paquete) {
        int longitud = 0;
        while (longitud < paquete.getLength()
                && paquete.getData()[paquete.getOffset() + longitud] != 0) {
            longitud++;
        }
        return new String(paquete.getData(), paquete.getOffset(),
                longitud, StandardCharsets.US_ASCII);
    }
}
