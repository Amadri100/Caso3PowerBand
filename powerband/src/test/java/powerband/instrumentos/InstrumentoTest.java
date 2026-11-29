package powerband.instrumentos;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.logging.LoggerPowerBand;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;

import static org.junit.jupiter.api.Assertions.assertFalse;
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

    private static final class InstrumentoDePrueba extends Instrumento {

        private InstrumentoDePrueba(
                String nombre, Sintetizador sintetizador) {
            super(nombre, sintetizador, new BusComandos());
        }
    }

    private static final class SintetizadorDePrueba implements Sintetizador {

        private int liberaciones;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void liberarTodasLasNotas() {
            liberaciones++;
        }
    }
}
