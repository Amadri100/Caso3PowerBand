package powerband.instrumentos;

import org.junit.jupiter.api.Test;

import powerband.comandos.BusComandos;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.Configuraciones;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ControlConfiguracionTest {

    @Test
    void usaLaAmplitudActualDeConfiguracion() {
        Configuraciones configuraciones = Configuraciones.getInstance();
        Object amplitudAnterior = configuraciones.getOpcion(
                Constantes.OPCION_AMPLITUD_GENERAL);
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Control control = new Control(sintetizador, new BusComandos());
        try {
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL, 0.4);

            control.procesarEvento(new EventoControl(
                    "control:test",
                    "control:button0",
                    TipoComponenteControl.BOTON,
                    1.0,
                    true,
                    false));

            assertEquals(0.4, sintetizador.ultimaNota.amplitud());
            assertEquals(0.4, control.amplitudActual());
        } finally {
            control.restablecerAFabrica();
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL,
                    amplitudAnterior);
        }
    }

    private static final class SintetizadorFalso implements Sintetizador {

        private ParametrosNota ultimaNota;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void iniciar(String voiceId, ParametrosNota parametros) {
            ultimaNota = parametros;
        }

        @Override
        public void actualizar(String voiceId, ParametrosNota parametros) {
            ultimaNota = parametros;
        }

        @Override
        public void liberarTodasLasNotas() {
        }
    }
}
