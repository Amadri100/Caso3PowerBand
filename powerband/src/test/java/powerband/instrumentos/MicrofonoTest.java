package powerband.instrumentos;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import powerband.comandos.BusComandos;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MicrofonoTest {

    @Test
    void sumaElIncrementoAntesDeAplicarLosLimites() {
        Microfono microfono = new Microfono();
        try {
            assertEquals(0.75, microfono.normalizarAmplitud(0.5), 0.000001);
            assertEquals(0.8, microfono.normalizarAmplitud(0.6), 0.000001);
            assertEquals(1.0, microfono.normalizarAmplitud(0.9), 0.000001);
            assertEquals(0.75, microfono.normalizarAmplitud(-1), 0.000001);
            assertThrows(IllegalArgumentException.class,
                    () -> microfono.normalizarAmplitud(Double.NaN));
            assertThrows(IllegalArgumentException.class,
                    () -> microfono.normalizarAmplitud(Double.POSITIVE_INFINITY));
        } finally {
            microfono.restablecerAFabrica();
        }
    }

    @Test
    void finalizaLaVozTrasSilencioYMuteLaDetieneInmediatamente() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Microfono microfono = new Microfono(sintetizador, new BusComandos());
        try {
            microfono.convertirFrecuencia(440.0, 0.8);
            assertTrue(microfono.vozActiva());

            microfono.procesarSilencio();
            microfono.finalizarVozTrasEspera();

            assertFalse(microfono.vozActiva());
            assertEquals(1, sintetizador.finalizaciones);

            microfono.convertirFrecuencia(440.0, 0.8);
            microfono.establecerSilencio(true);

            assertFalse(microfono.vozActiva());
            assertEquals(2, sintetizador.finalizaciones);
            microfono.convertirFrecuencia(440.0, 0.8);
            assertEquals(2, sintetizador.inicios);
        } finally {
            microfono.restablecerAFabrica();
        }
    }

    @Test
    void permiteVolverAProgramarLaLiberacionTrasRestablecerse() {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Microfono microfono = new Microfono(sintetizador, new BusComandos());
        try {
            microfono.restablecerAFabrica();
            microfono.reemplazarSintetizador(sintetizador);

            microfono.convertirFrecuencia(440.0, 0.8);
            microfono.procesarSilencio();
            microfono.finalizarVozTrasEspera();

            assertFalse(microfono.vozActiva());
            assertEquals(1, sintetizador.finalizaciones);
        } finally {
            microfono.restablecerAFabrica();
        }
    }

    @Test
    void liberaLaVozSiLaCapturaDejaDeEnviarMuestras() throws Exception {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Microfono microfono = new Microfono(sintetizador, new BusComandos());
        try {
            microfono.convertirFrecuencia(440.0, 0.8);

            assertTrue(sintetizador.finalizada.await(2, TimeUnit.SECONDS));
            assertFalse(microfono.vozActiva());
            assertEquals(1, sintetizador.finalizaciones);
        } finally {
            microfono.restablecerAFabrica();
        }
    }

    @Test
    void finalizaLaVozAunqueSeRepitanLasNotificacionesDeSilencio()
            throws Exception {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        Microfono microfono = new Microfono(sintetizador, new BusComandos());
        ScheduledExecutorService silencios =
                Executors.newSingleThreadScheduledExecutor();
        try {
            microfono.convertirFrecuencia(440.0, 0.8);
            silencios.scheduleAtFixedRate(
                    microfono::procesarSilencio, 0, 10, TimeUnit.MILLISECONDS);

            assertTrue(sintetizador.finalizada.await(1, TimeUnit.SECONDS));
            assertFalse(microfono.vozActiva());
            assertEquals(1, sintetizador.finalizaciones);
        } finally {
            silencios.shutdownNow();
            microfono.restablecerAFabrica();
        }
    }

    @Test
    void ignoraUnaFinalizacionAtrasadaSiLlegaUnaFrecuenciaNueva()
            throws Exception {
        SintetizadorFalso sintetizador = new SintetizadorFalso();
        TemporizadorPrueba temporizador = new TemporizadorPrueba();
        Microfono microfono = new Microfono(
                sintetizador, new BusComandos(), temporizador);
        try {
            synchronized (microfono) {
                microfono.convertirFrecuencia(440.0, 0.8);
                assertTrue(temporizador.tareaIniciada.await(
                        1, TimeUnit.SECONDS));

                microfono.convertirFrecuencia(880.0, 0.8);
            }

            assertTrue(microfono.vozActiva());
            assertEquals(1, sintetizador.inicios);
            assertEquals(0, sintetizador.finalizaciones);
        } finally {
            temporizador.shutdownNow();
            microfono.restablecerAFabrica();
        }
    }

    private static final class TemporizadorPrueba
            extends ScheduledThreadPoolExecutor {

        private final CountDownLatch tareaIniciada = new CountDownLatch(1);

        private TemporizadorPrueba() {
            super(1);
        }

        @Override
        public ScheduledFuture<?> schedule(
                Runnable tarea, long demora, TimeUnit unidad) {
            return super.schedule(() -> {
                tareaIniciada.countDown();
                tarea.run();
            }, demora, unidad);
        }
    }

    private static final class SintetizadorFalso implements Sintetizador {

        private boolean vozActiva;
        private int inicios;
        private int finalizaciones;
        private final CountDownLatch finalizada = new CountDownLatch(1);

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void iniciar(String voiceId, ParametrosNota parametros) {
            vozActiva = true;
            inicios++;
        }

        @Override
        public void finalizar(String voiceId) {
            vozActiva = false;
            finalizaciones++;
            finalizada.countDown();
        }

        @Override
        public boolean tieneVoz(String voiceId) {
            return vozActiva;
        }

        @Override
        public void liberarTodasLasNotas() {
            vozActiva = false;
        }
    }
}
