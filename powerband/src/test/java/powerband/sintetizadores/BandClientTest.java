package powerband.sintetizadores;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import powerband.util.Configuraciones;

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
    void bajoMantieneVocesIndependientesYEnviaNotasPuntuales()
            throws Exception {
        amplitudAnterior = configuraciones.getOpcion(
                powerband.util.Constantes.OPCION_AMPLITUD_GENERAL);
        configuraciones.setOpcion(
                powerband.util.Constantes.OPCION_AMPLITUD_GENERAL, 0.5);

        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket receptor = new DatagramSocket(0, loopback);
             BandClient cliente = new BandClient(loopback.getHostAddress(),
                     receptor.getLocalPort(), configuraciones)) {
            receptor.setSoTimeout(2000);

            cliente.startBass("primera", 48, 0.8f);
            List<Object> inicio = recibirMensajeOsc(receptor);
            int primerNodo = (Integer) inicio.get(2);
            assertEquals(List.of("/s_new", "stringBass", primerNodo, 0, 1,
                    "note", 48, "durMs", 1, "sostenida", 1,
                    "gate", 1, "amp", 0.4f), inicio);

            cliente.startBass("segunda", 55, 0.6f);
            List<Object> segundoInicio = recibirMensajeOsc(receptor);
            int segundoNodo = (Integer) segundoInicio.get(2);
            assertTrue(primerNodo != segundoNodo);
            assertEquals(List.of("/s_new", "stringBass", segundoNodo, 0, 1,
                    "note", 55, "durMs", 1, "sostenida", 1,
                    "gate", 1, "amp", 0.3f), segundoInicio);

            cliente.setBassNote("primera", 52);
            assertEquals(List.of("/n_set", primerNodo, "note", 52),
                    recibirMensajeOsc(receptor));
            cliente.setBassAmplitude("primera", 0.4f);
            assertEquals(List.of("/n_set", primerNodo, "amp", 0.2f),
                    recibirMensajeOsc(receptor));
            cliente.stopBass("primera");
            assertEquals(List.of("/n_set", primerNodo, "gate", 0),
                    recibirMensajeOsc(receptor));
            assertFalse(cliente.isVoiceActive("primera"));
            assertTrue(cliente.isVoiceActive("segunda"));
            cliente.stopBass("segunda");
            assertEquals(List.of("/n_set", segundoNodo, "gate", 0),
                    recibirMensajeOsc(receptor));

            cliente.playBass(48, 500, 0.8f);
            List<Object> puntual = recibirMensajeOsc(receptor);
            int nodoPuntual = (Integer) puntual.get(2);
            assertEquals(List.of("/s_new", "stringBass", nodoPuntual, 0, 1,
                    "note", 48, "durMs", 500, "sostenida", 0,
                    "gate", 1, "amp", 0.4f), puntual);
        }
    }

    private static List<Object> recibirMensajeOsc(DatagramSocket receptor)
            throws IOException {
        DatagramPacket paquete = new DatagramPacket(new byte[512], 512);
        receptor.receive(paquete);
        ByteBuffer datos = ByteBuffer.wrap(paquete.getData(), 0, paquete.getLength());
        List<Object> mensaje = new ArrayList<>();
        mensaje.add(leerCadenaOsc(datos));
        String tipos = leerCadenaOsc(datos);
        for (int indice = 1; indice < tipos.length(); indice++) {
            switch (tipos.charAt(indice)) {
                case 's' -> mensaje.add(leerCadenaOsc(datos));
                case 'i' -> mensaje.add(datos.getInt());
                case 'f' -> mensaje.add(datos.getFloat());
                default -> throw new IllegalArgumentException(
                        "Tipo OSC inesperado: " + tipos.charAt(indice));
            }
        }
        return mensaje;
    }

    private static String leerCadenaOsc(ByteBuffer datos) {
        int inicio = datos.position();
        while (datos.get() != 0) {
            // Buscar el terminador para respetar el relleno OSC.
        }
        int fin = datos.position() - 1;
        String valor = new String(datos.array(), inicio, fin - inicio,
                StandardCharsets.US_ASCII);
        datos.position((datos.position() + 3) & ~3);
        return valor;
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
