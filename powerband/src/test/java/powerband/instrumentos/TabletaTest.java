package powerband.instrumentos;

import org.junit.jupiter.api.Test;

import powerband.comandos.Comando;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TabletaTest {

    @Test
    void convierteLaPosicionXEnNotaMidiRedondeada() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Tableta tableta = new Tableta(sintetizador);

        Comando comando = tableta.convertirPosicion(0.5, 0.25, 0.5);

        assertNotNull(comando);
        assertEquals(64, sintetizador.ultimaNota.notaMidi());
        assertEquals(0.5, sintetizador.ultimaNota.amplitud());
        assertEquals(Constantes.DURACION_NOTA_ENTRADA_MS,
                sintetizador.ultimaNota.duracionMs());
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

    private static final class SintetizadorFalso implements Sintetizador {
        private ParametrosNota ultimaNota;

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void ejecutarPuntual(ParametrosNota parametros) {
            ultimaNota = parametros;
        }

        @Override
        public void liberarTodasLasNotas() {
        }
    }
}
