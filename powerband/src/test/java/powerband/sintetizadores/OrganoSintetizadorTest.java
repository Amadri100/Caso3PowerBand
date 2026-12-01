package powerband.sintetizadores;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class OrganoSintetizadorTest {

    @Test
    void aplicaAmplitudRecibidaATodasLasParcialesPuntuales()
            throws Exception {
        BandClientFalso cliente = new BandClientFalso();
        OrganoSintetizador sintetizador = new OrganoSintetizador(
                cliente,
                () -> new OrganoSintetizador.ProgramadorNotas() {
                    @Override
                    public OrganoSintetizador.TareaProgramada programar(
                            Runnable tarea, long demoraMs) {
                        return () -> { };
                    }

                    @Override
                    public void cerrar() {
                    }
                });
        try {
            sintetizador.ejecutarPuntual(
                    new ParametrosNota(60, 300, 0.4));

            assertArrayEquals(
                    new float[] {0.4f, 0.2f, 0.1f},
                    cliente.amplitudes);
        } finally {
            cliente.close();
        }
    }

    private static final class BandClientFalso extends BandClient {

        private float[] amplitudes;

        private BandClientFalso() throws IOException {
            super("127.0.0.1", 1);
        }

        @Override
        public synchronized void noteOn(
                int nota, float[] razones, float[] amplitudes) {
            this.amplitudes = amplitudes.clone();
        }

        @Override
        public synchronized void noteOff(int nota) {
        }

        @Override
        public synchronized void allNotesOff() {
        }
    }
}
