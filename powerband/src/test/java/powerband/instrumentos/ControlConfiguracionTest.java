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

            assertEquals(1.0, sintetizador.ultimaNota.amplitud(), 0.0001);
            assertEquals(0.2, control.amplitudActual(), 0.0001);
        } finally {
            control.restablecerAFabrica();
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL,
                    amplitudAnterior);
        }
    }

    @Test
    void gatillosIzquierdoYZAjustanElVolumenEnAmbosSentidos() {
        Configuraciones configuraciones = Configuraciones.getInstance();
        Object amplitudAnterior = configuraciones.getOpcion(
                Constantes.OPCION_AMPLITUD_GENERAL);
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Control control = new Control(sintetizador, new BusComandos());
        try {
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL, 0.4);
            control.procesarEvento(new EventoControl(
                    "control:test", "control:button0",
                    TipoComponenteControl.BOTON, 1.0, true, false));

            control.procesarEvento(new EventoControl(
                    "control:test", "control:rz",
                    TipoComponenteControl.GATILLO, 1.0, true, true));
            assertEquals(0.4, control.amplitudActual(), 0.0001);
            assertEquals(1.0, sintetizador.ultimaNota.amplitud(), 0.0001);

            control.procesarEvento(new EventoControl(
                    "control:test", "control:pov",
                    TipoComponenteControl.SOMBRERO, 0.0, true, false));
            assertEquals(
                    1.0, sintetizador.ultimaNotaPuntual.amplitud(), 0.0001);

            control.procesarEvento(new EventoControl(
                    "control:test", "control:z",
                    TipoComponenteControl.GATILLO, 1.0, true, true));
            assertEquals(0.2, control.amplitudActual(), 0.0001);

            control.procesarEvento(new EventoControl(
                    "control:test", "control:rz",
                    TipoComponenteControl.GATILLO, -1.0, false, true));
            assertEquals(0.0, control.amplitudActual(), 0.0001);
            assertEquals(1.0, sintetizador.ultimaNota.amplitud(), 0.0001);
        } finally {
            control.restablecerAFabrica();
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL,
                    amplitudAnterior);
        }
    }

    @Test
    void botonesL2YR2DigitalesAjustanElVolumenYNoTocanNotas() {
        Configuraciones configuraciones = Configuraciones.getInstance();
        Object amplitudAnterior = configuraciones.getOpcion(
                Constantes.OPCION_AMPLITUD_GENERAL);
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Control control = new Control(sintetizador, new BusComandos());
        try {
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL, 0.6);
            control.procesarEvento(new EventoControl(
                    "control:test", "control:button0",
                    TipoComponenteControl.BOTON, 1.0, true, false));

            control.procesarEvento(new EventoControl(
                    "control:test", "control:l2",
                    TipoComponenteControl.BOTON, 1.0, true, false));
            assertEquals(0.0, control.amplitudActual(), 0.0001);

            control.procesarEvento(new EventoControl(
                    "control:test", "control:r2",
                    TipoComponenteControl.BOTON, 1.0, true, false));
            assertEquals(0.3, control.amplitudActual(), 0.0001);
            assertEquals("control:button0", sintetizador.ultimaVoz);

            control.procesarEvento(new EventoControl(
                    "control:test", "control:l2",
                    TipoComponenteControl.BOTON, 0.0, false, false));
            assertEquals(0.6, control.amplitudActual(), 0.0001);
            control.procesarEvento(new EventoControl(
                    "control:test", "control:r2",
                    TipoComponenteControl.BOTON, 0.0, false, false));
            assertEquals(0.3, control.amplitudActual(), 0.0001);
        } finally {
            control.restablecerAFabrica();
            configuraciones.setOpcion(
                    Constantes.OPCION_AMPLITUD_GENERAL,
                    amplitudAnterior);
        }
    }

    private static final class SintetizadorFalso implements Sintetizador {

        private ParametrosNota ultimaNota;
        private ParametrosNota ultimaNotaPuntual;
        private String ultimaVoz;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void iniciar(String voiceId, ParametrosNota parametros) {
            ultimaVoz = voiceId;
            ultimaNota = parametros;
        }

        @Override
        public void actualizar(String voiceId, ParametrosNota parametros) {
            ultimaVoz = voiceId;
            ultimaNota = parametros;
        }

        @Override
        public void ejecutarPuntual(ParametrosNota parametros) {
            ultimaNotaPuntual = parametros;
        }

        @Override
        public void liberarTodasLasNotas() {
        }
    }
}
