package powerband.instrumentos;

import org.junit.jupiter.api.Test;

import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class TabletaTest {

    @Test
    void convierteLaPosicionXEnNotaMidiRedondeada() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Tableta tableta = new Tableta(sintetizador);

        tableta.convertirPosicion(0.5, 0.25, 0.5);

        assertEquals(67, sintetizador.ultimaNota.notaMidi());
        assertEquals(0.5, sintetizador.ultimaNota.amplitud());
        assertNull(sintetizador.ultimaNota.duracionMs());
        assertEquals(Constantes.VOICE_ID_TABLETA,
                sintetizador.ultimoInicioVoiceId);
        assertTrue(tableta.vozActiva());
    }

    @Test
    void usaLosExtremosMidiPermitidos() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Tableta tableta = new Tableta(sintetizador);

        tableta.convertirPosicion(0.0, 0.0, 0.0);
        assertEquals(Constantes.NOTA_MIDI_MINIMA,
                sintetizador.ultimaNota.notaMidi());

        tableta.convertirPosicion(1.0, 1.0, 1.0);
        assertEquals(Constantes.NOTA_MIDI_MAXIMA,
                sintetizador.ultimaNota.notaMidi());
        assertEquals(1.0, sintetizador.ultimaNota.amplitud());
    }

    @Test
    void rechazaValoresNoFinitosFueraDeRango() {
        Tableta tableta = new Tableta(new SintetizadorFalso());

        assertThrows(IllegalArgumentException.class,
                () -> tableta.convertirPosicion(Double.NaN, 0.5, 0.5));
        assertThrows(IllegalArgumentException.class,
                () -> tableta.convertirPosicion(-0.1, 0.5, 0.5));
        assertThrows(IllegalArgumentException.class,
                () -> tableta.convertirPosicion(0.5, 1.1, 0.5));
        assertThrows(IllegalArgumentException.class,
                () -> tableta.convertirPosicion(0.5, 0.5, Double.POSITIVE_INFINITY));
    }

    @Test
    void sinSintetizadorNoCreaComando() {
        Tableta tableta = new Tableta();

        assertNull(tableta.convertirPosicion(0.5, 0.5, 0.5));
    }

    @Test
    void actualizaLaMismaVozAlMoverXoY() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Tableta tableta = new Tableta(sintetizador);

        tableta.convertirPosicion(0.25, 0.0, 0.4);
        tableta.convertirPosicion(0.50, 0.50, 0.8);

        assertEquals(Constantes.VOICE_ID_TABLETA,
                sintetizador.ultimoInicioVoiceId);
        assertEquals(Constantes.VOICE_ID_TABLETA,
                sintetizador.ultimaActualizacionVoiceId);
        assertEquals(70, sintetizador.ultimaNota.notaMidi());
        assertEquals(0.8, sintetizador.ultimaNota.amplitud());
        assertEquals(1, sintetizador.inicios);
    }

    @Test
    void restablecerFinalizaLaVozYRetiraElSintetizador() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Tableta tableta = new Tableta(sintetizador);
        tableta.convertirPosicion(0.5, 0.5, 0.5);

        tableta.restablecerAFabrica();

        assertFalse(tableta.vozActiva());
        assertFalse(tableta.tieneSintetizador());
        assertEquals(Constantes.VOICE_ID_TABLETA,
                sintetizador.ultimaFinalizacionVoiceId);
        assertEquals(1, sintetizador.liberaciones);
    }

    private static final class SintetizadorFalso implements Sintetizador {
        private ParametrosNota ultimaNota;
        private String ultimoInicioVoiceId;
        private String ultimaActualizacionVoiceId;
        private String ultimaFinalizacionVoiceId;
        private int inicios;
        private int liberaciones;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void ejecutarPuntual(ParametrosNota parametros) {
            ultimaNota = parametros;
        }

        @Override
        public void iniciar(String voiceId, ParametrosNota parametros) {
            ultimoInicioVoiceId = voiceId;
            ultimaNota = parametros;
            inicios++;
        }

        @Override
        public void actualizar(String voiceId, ParametrosNota parametros) {
            ultimaActualizacionVoiceId = voiceId;
            ultimaNota = parametros;
        }

        @Override
        public void finalizar(String voiceId) {
            ultimaFinalizacionVoiceId = voiceId;
        }

        @Override
        public boolean tieneVoz(String voiceId) {
            return true;
        }

        @Override
        public void liberarTodasLasNotas() {
            liberaciones++;
        }
    }
}
