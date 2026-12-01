package powerband.instrumentos;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.logging.LoggerPowerBand;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentoTest {

    @TempDir
    Path carpetaTemporal;

    @BeforeEach
    void configurarLogger() {
        LoggerPowerBand.cambiarPath(carpetaTemporal);
    }

    @Test
    void usaUnSoloSintetizadorYPermiteReemplazarlo() {
        SintetizadorDePrueba primero = new SintetizadorDePrueba();
        SintetizadorDePrueba segundo = new SintetizadorDePrueba();
        InstrumentoDePrueba instrumento =
                new InstrumentoDePrueba("prueba", primero);

        assertSame(primero, instrumento.reemplazarSintetizador(segundo));
        assertSame(segundo, instrumento.sintetizador());
    }

    @Test
    void informaSinSintetizadorSinCrearComandos() throws Exception {
        InstrumentoDePrueba instrumento =
                new InstrumentoDePrueba("prueba", null);

        assertFalse(instrumento.tieneSintetizador());
        assertFalse(instrumento.ejecutarNotaPuntual(
                new ParametrosNota(60, 500)));
        assertFalse(instrumento.iniciarNota(
                "voz-1", new ParametrosNota(60)));

        String log = Files.readString(
                carpetaTemporal.resolve("powerband.log"),
                StandardCharsets.UTF_8);
        assertTrue(log.contains("[info]"));
        assertTrue(log.contains("no tiene sintetizador"));
    }

    @Test
    void restablecerAFabricaRetiraElSintetizador() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        InstrumentoDePrueba instrumento =
                new InstrumentoDePrueba("prueba", sintetizador);

        instrumento.restablecerAFabrica();

        assertFalse(instrumento.tieneSintetizador());
        assertNull(instrumento.sintetizador());
        assertTrue(sintetizador.liberaciones >= 1);
    }

    @Test
    void botonIniciaUnaVozYSoltarLaFinaliza() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);

        Comando pulsacion = control.procesarEvento(new powerband.input.EventoControl(
                "control:GAMEPAD:Mando",
                "control:button0",
                powerband.input.TipoComponenteControl.BOTON,
                1.0,
                true,
                false));

        assertNull(pulsacion);
        assertTrue(control.botonesActivos("control:button0"));

        control.procesarEvento(new powerband.input.EventoControl(
                "control:GAMEPAD:Mando",
                "control:button0",
                powerband.input.TipoComponenteControl.BOTON,
                0.0,
                false,
                false));

        assertFalse(control.botonesActivos("control:button0"));
    }

    @Test
    void joystickIniciaActualizaYFinalizaUnaVoz() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);
        String voiceId = "control:x";

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", voiceId,
                TipoComponenteControl.EJE, 0.5, false, true));
        assertTrue(control.joystickActivo(voiceId));

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", voiceId,
                TipoComponenteControl.EJE, 0.8, false, true));
        assertTrue(control.joystickActivo(voiceId));

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", voiceId,
                TipoComponenteControl.EJE, 0.0, false, false));
        assertFalse(control.joystickActivo(voiceId));
    }

    @Test
    void microfonoIniciaActualizaUnaVozYLimitaAmplitud() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Microfono microfono = new Microfono(sintetizador);

        microfono.convertirFrecuencia(440.0, 0.4);
        assertTrue(microfono.vozActiva());
        assertEquals(1, sintetizador.inicios);

        microfono.convertirFrecuencia(880.0, 1.5);
        assertEquals(1, sintetizador.inicios);
        assertEquals(1, sintetizador.actualizaciones);
        assertEquals(81, sintetizador.notaActualizada);
        assertEquals(1.0, sintetizador.amplitudActualizada, 0.0001);
    }

    @Test
    void microfonoCancelaLaFinalizacionCuandoLlegaOtraFrecuencia() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Microfono microfono = new Microfono(sintetizador);

        microfono.convertirFrecuencia(440.0, 0.8);
        microfono.procesarSilencio();
        microfono.convertirFrecuencia(441.0, 0.8);

        assertTrue(microfono.vozActiva());
        assertEquals(1, sintetizador.inicios);
    }

    @Test
    void microfonoRestablecerFinalizaLaVoz() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Microfono microfono = new Microfono(sintetizador);

        microfono.convertirFrecuencia(440.0, 0.8);
        microfono.restablecerAFabrica();

        assertFalse(microfono.vozActiva());
        assertFalse(microfono.tieneSintetizador());
        assertTrue(sintetizador.finalizaciones >= 1);
    }

    @Test
    void gatillosModificanAmplitudDentroDelRango() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:rz",
                TipoComponenteControl.GATILLO, 1.0, true, true));
        assertTrue(control.amplitudActual() > 1.0
                - Constantes.AMPLITUD_INCREMENTO_GATILLO_DERECHO);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:lz",
                TipoComponenteControl.GATILLO, 1.0, true, true));
        assertTrue(control.amplitudActual() >= 0.0);
        assertTrue(control.amplitudActual() <= 1.0);
        assertEquals(0, sintetizador.ejecucionesPuntuales);
    }

    @Test
    void ambosGatillosSeCombinanIndependientemente() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:rz",
                TipoComponenteControl.GATILLO, 1.0, true, true));
        assertEquals(1.0, control.amplitudActual(), 0.0001);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:lz",
                TipoComponenteControl.GATILLO, 1.0, true, true));
        assertEquals(0.75, control.amplitudActual(), 0.0001);
        assertEquals(0, sintetizador.ejecucionesPuntuales);
    }

    @Test
    void botonSuperiorGeneraUnaNotaPuntualConAntirrebote() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:l1",
                TipoComponenteControl.BOTON, 1.0, true, false));
        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:l1",
                TipoComponenteControl.BOTON, 1.0, true, false));

        assertEquals(1, sintetizador.ejecucionesPuntuales);
    }

    @Test
    void flechaIniciaActualizaYProgramaFinalizacion() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:pov",
                TipoComponenteControl.SOMBRERO,
                0.0, true, false));

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:pov",
                TipoComponenteControl.SOMBRERO,
                0.25, true, false));

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:pov",
                TipoComponenteControl.SOMBRERO,
                -1.0, false, false));
        assertEquals(2, sintetizador.ejecucionesPuntuales);
        assertEquals(0, sintetizador.inicios);
        assertEquals(
                Constantes.DURACION_NOTA_SUPERIOR_CONTROL_MS,
                sintetizador.ultimaNotaPuntual.duracionMs());
        assertEquals(Constantes.NOTA_FLECHA_DERECHA,
                sintetizador.ultimaNotaPuntual.notaMidi());
    }

    @Test
    void gatilloActualizaTodasLasNotasSostenidas() {
        SintetizadorDePrueba sintetizador = new SintetizadorDePrueba();
        Control control = new Control(sintetizador);

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:button0",
                TipoComponenteControl.BOTON, 1.0, true, false));
        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:x",
                TipoComponenteControl.EJE, 0.5, false, true));

        control.procesarEvento(new EventoControl(
                "control:GAMEPAD:Mando", "control:rz",
                TipoComponenteControl.GATILLO, 1.0, true, true));

        assertEquals(1.0, control.amplitudActual(), 0.0001);
        assertTrue(control.botonesActivos("control:button0"));
        assertTrue(control.joystickActivo("control:x"));
    }

    private static final class InstrumentoDePrueba extends Instrumento {

        private InstrumentoDePrueba(
                String nombre, Sintetizador sintetizador) {
            super(nombre, sintetizador, new BusComandos());
        }
    }

    private static final class SintetizadorDePrueba implements Sintetizador {

        private int liberaciones;
        private int ejecucionesPuntuales;
        private int inicios;
        private int actualizaciones;
        private int finalizaciones;
        private int notaActualizada;
        private double amplitudActualizada;
        private boolean vozActiva;
        private ParametrosNota ultimaNotaPuntual;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void liberarTodasLasNotas() {
            liberaciones++;
        }

        @Override
        public void ejecutarPuntual(ParametrosNota parametros) {
            ejecucionesPuntuales++;
            ultimaNotaPuntual = parametros;
        }

        @Override
        public void iniciar(String voiceId, ParametrosNota parametros) {
            inicios++;
            vozActiva = true;
        }

        @Override
        public void actualizar(String voiceId, ParametrosNota parametros) {
            actualizaciones++;
            notaActualizada = parametros.notaMidi();
            amplitudActualizada = parametros.amplitud();
        }

        @Override
        public void finalizar(String voiceId) {
            finalizaciones++;
            vozActiva = false;
        }

        @Override
        public boolean tieneVoz(String voiceId) {
            return vozActiva;
        }
    }
}
