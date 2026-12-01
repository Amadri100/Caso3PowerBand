package powerband.instrumentos;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import powerband.comandos.BusComandos;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.AjusteAmplitudGatillos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AjusteAmplitudGatillosTest {

    @Test
    void modificaLaAmplitudConAmbosGatillosYValidaPresiones() {
        AjusteAmplitudGatillos ajuste = new AjusteAmplitudGatillos();

        assertEquals(0.5, ajuste.aplicar(1.0), 0.0001);
        ajuste.establecerPresion(true, 1.0);
        assertEquals(1.0, ajuste.aplicar(1.0), 0.0001);
        ajuste.establecerPresion(false, 1.0);
        assertEquals(0.5, ajuste.aplicar(1.0), 0.0001);
        ajuste.establecerPresion(true, 0.0);
        assertEquals(0.0, ajuste.aplicar(1.0), 0.0001);
        assertEquals(0.0, ajuste.aplicar(0.8), 0.0001);

        assertThrows(IllegalArgumentException.class,
                () -> ajuste.establecerPresion(true, 1.1));
        assertThrows(IllegalArgumentException.class,
                () -> ajuste.aplicar(Double.NaN));
    }

    @Test
    void actualizaLasVocesActivasDeTodosLosInstrumentosCompartidos() {
        AjusteAmplitudGatillos ajuste = new AjusteAmplitudGatillos();
        SintetizadorFalso controlSintetizador = new SintetizadorFalso();
        SintetizadorFalso microfonoSintetizador = new SintetizadorFalso();
        SintetizadorFalso tabletaSintetizador = new SintetizadorFalso();
        Control control = new Control(
                controlSintetizador, new BusComandos(), ajuste);
        Microfono microfono = new Microfono(
                ajuste, microfonoSintetizador, new BusComandos());
        Tableta tableta = new Tableta(
                tabletaSintetizador, new BusComandos(), ajuste);

        try {
            control.procesarEvento(new EventoControl(
                    "control:test", "control:button0",
                    TipoComponenteControl.BOTON, 1.0, true, false));
            microfono.convertirFrecuencia(440.0, 0.8);
            tableta.convertirPosicion(0.5, 0.5, 0.7);

            control.procesarEvento(new EventoControl(
                    "control:test", "control:gatillo-derecho",
                    TipoComponenteControl.GATILLO, 1.0, true, true));

            assertEquals(1, controlSintetizador.actualizaciones);
            assertEquals(1, microfonoSintetizador.actualizaciones);
            assertEquals(1, tabletaSintetizador.actualizaciones);
        } finally {
            microfono.restablecerAFabrica();
            tableta.restablecerAFabrica();
            control.restablecerAFabrica();
        }
    }

    private static final class SintetizadorFalso implements Sintetizador {

        private final Set<String> voces = new HashSet<>();
        private int actualizaciones;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void iniciar(String voiceId, ParametrosNota parametros) {
            voces.add(voiceId);
        }

        @Override
        public void actualizar(String voiceId, ParametrosNota parametros) {
            if (voces.contains(voiceId)) {
                actualizaciones++;
            }
        }

        @Override
        public void finalizar(String voiceId) {
            voces.remove(voiceId);
        }

        @Override
        public boolean tieneVoz(String voiceId) {
            return voces.contains(voiceId);
        }

        @Override
        public void liberarTodasLasNotas() {
            voces.clear();
        }
    }
}
