package powerband.grabaciones;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import powerband.archivos.ArchivoRegistros;
import powerband.archivos.ComandoGrabado;
import powerband.comandos.Comando;
import powerband.comandos.ComandoInicio;
import powerband.comandos.ComandoActualizacion;
import powerband.comandos.BusComandos;
import powerband.comandos.TipoAccion;
import powerband.excepciones.EstadoInvalidoException;
import powerband.logging.LoggerPowerBand;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrabadorTest {

    @TempDir
    Path carpetaTemporal;

    @BeforeEach
    void configurarLogger() {
        LoggerPowerBand.cambiarPath(carpetaTemporal);
    }

    @AfterEach
    void restaurarLogger() {
        LoggerPowerBand.cambiarPath(Path.of(Constantes.RUTA_LOGS));
    }

    @Test
    void iniciaDetieneYRechazaOperacionesRepetidas() throws IOException {
        AtomicLong reloj = new AtomicLong(100_000L);
        Grabador grabador = new Grabador(carpetaTemporal, reloj::get);

        grabador.iniciar();
        assertTrue(grabador.estaGrabando());
        assertEquals(0, grabador.cantidadComandos());
        assertEquals(0, Files.size(grabador.archivoSesionTemporal()));

        assertThrows(EstadoInvalidoException.class, grabador::iniciar);
        grabador.detener();

        assertFalse(grabador.estaGrabando());
        assertEquals(0, grabador.cantidadComandos());
        assertThrows(EstadoInvalidoException.class, grabador::detener);
        assertEquals(100_000L, reloj.get());
    }

    @Test
    void registraTiempoRelativoComandosYParametros() throws IOException {
        AtomicLong reloj = new AtomicLong(10_000_000L);
        Grabador grabador = new Grabador(carpetaTemporal, reloj::get);
        grabador.iniciar();

        grabador.comandoEnviado(
                new ComandoInicio(new SintetizadorPrueba(), "voz",
                        new ParametrosNota(60, null, 0.75)),
                11_500_999L);

        assertEquals(1, grabador.cantidadComandos());

        try (ArchivoRegistros<ComandoGrabado> archivo =
                crearArchivo(grabador.archivoSesionTemporal())) {
            ComandoGrabado registro = archivo.leer(0);
            assertEquals(1, registro.tiempoRelativoMillis());
            assertEquals(IdSintetizador.PIANO,
                    registro.idSintetizador());
            assertEquals(TipoAccion.INICIO, registro.tipoAccion());
            assertArrayEquals(new double[] {60.0, 0.75},
                    registro.parametros());
        }

        grabador.detener();
    }

    @Test
    void rechazaMomentosAnteriorAlInicio() throws IOException {
        Grabador grabador = new Grabador(
                carpetaTemporal, () -> 10_000_000L);
        grabador.iniciar();

        assertFalse(grabador.comandoEnviado(
                new ComandoPrueba(TipoAccion.PUNTUAL,
                        new double[] {60.0}),
                9_999_999L));
        assertEquals(0, grabador.cantidadComandos());
        assertThrows(IllegalArgumentException.class, grabador::detener);
    }

    @Test
    void ignoraComandosDespuesDeDetener() throws IOException {
        Grabador grabador = new Grabador(
                carpetaTemporal, () -> 50_000_000L);
        grabador.iniciar();
        grabador.detener();

        grabador.comandoEnviado(
                new ComandoPrueba(TipoAccion.PUNTUAL,
                        new double[] {60.0}),
                51_000_000L);

        assertFalse(Files.isDirectory(grabador.archivoSesionTemporal()));
    }

    @Test
    void capturaVozPreexistenteYCierraSinAlterarElSonido() throws IOException {
        AtomicLong reloj = new AtomicLong(100_000_000L);
        SintetizadorFalso sintetizador = new SintetizadorFalso(IdSintetizador.PIANO);
        ParametrosNota inicial = new ParametrosNota(60, null, 0.5);
        ParametrosNota cambio = new ParametrosNota(62, null, 0.8);
        ComandoInicio inicio = new ComandoInicio(sintetizador, "en-vivo", inicial);
        inicio.ejecutar();
        Grabador grabador = new Grabador(carpetaTemporal, reloj::get);
        grabador.iniciarConVoces(List.of(inicio));
        reloj.addAndGet(5_000_000L);
        ComandoActualizacion actualizacion =
                new ComandoActualizacion(sintetizador, "en-vivo", cambio);
        actualizacion.ejecutar();
        assertTrue(grabador.comandoEnviado(actualizacion, reloj.get()));
        reloj.addAndGet(7_000_000L);
        grabador.detener();

        assertEquals(List.of(TipoAccion.INICIO, TipoAccion.ACTUALIZACION),
                sintetizador.accionesEjecutadas);
        assertTrue(sintetizador.tieneVoz("en-vivo"));
        try (ArchivoRegistros<ComandoGrabado> archivo =
                crearArchivo(grabador.archivoSesionTemporal())) {
            ComandoGrabado primero = archivo.leer(0);
            ComandoGrabado segundo = archivo.leer(Constantes.TAMANO_COMANDO_GRABADO);
            ComandoGrabado tercero = archivo.leer(2L * Constantes.TAMANO_COMANDO_GRABADO);
            assertEquals(0, primero.tiempoRelativoMillis());
            assertEquals(5, segundo.tiempoRelativoMillis());
            assertEquals(12, tercero.tiempoRelativoMillis());
            assertEquals(TipoAccion.FINALIZACION, tercero.tipoAccion());
            assertEquals(primero.identificadorVoz(), segundo.identificadorVoz());
            assertEquals(primero.identificadorVoz(), tercero.identificadorVoz());
        }
    }

    @Test
    void liberarVocesDuranteGrabacionRegistraCierreEnEseMomento() throws IOException {
        SintetizadorFalso sintetizador = new SintetizadorFalso(IdSintetizador.PIANO);
        BusComandos bus = new BusComandos();
        Grabador grabador = new Grabador(carpetaTemporal);
        grabador.iniciar();
        bus.registrarObservador(grabador);
        ComandoInicio inicio = new ComandoInicio(sintetizador, "voz",
                new ParametrosNota(60, null, 0.5));
        synchronized (bus) {
            inicio.ejecutar();
            bus.publicar(inicio, System.nanoTime());
        }
        bus.liberarVoces(sintetizador);
        assertTrue(bus.vocesActivas().isEmpty());
        assertEquals(2, grabador.cantidadComandos());
        grabador.detener();
        assertEquals(2, grabador.cantidadComandos());
        try (ArchivoRegistros<ComandoGrabado> archivo =
                crearArchivo(grabador.archivoSesionTemporal())) {
            assertEquals(TipoAccion.FINALIZACION,
                    archivo.leer(Constantes.TAMANO_COMANDO_GRABADO).tipoAccion());
        }
    }

    private ArchivoRegistros<ComandoGrabado> crearArchivo(Path ruta) {
        return new ArchivoRegistros<>(
                ruta,
                Constantes.TAMANO_COMANDO_GRABADO,
                ComandoGrabado::desdeBytes,
                ComandoGrabado::serializar);
    }

    private static void assertArrayEquals(double[] esperado,
            double[] obtenido) {
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                esperado, obtenido);
    }

    private static final class ComandoPrueba implements Comando {

        private final TipoAccion tipoAccion;
        private final double[] parametros;

        private ComandoPrueba(TipoAccion tipoAccion,
                double[] parametros) {
            this.tipoAccion = tipoAccion;
            this.parametros = parametros.clone();
        }

        @Override
        public void ejecutar() {
        }

        @Override
        public powerband.sintetizadores.Sintetizador destino() {
            return new SintetizadorPrueba();
        }

        @Override
        public TipoAccion tipoAccion() {
            return tipoAccion;
        }

        @Override
        public double[] parametros() {
            return parametros.clone();
        }
    }

    private static final class SintetizadorPrueba
            implements Sintetizador {

        @Override
        public IdSintetizador id() {
            return IdSintetizador.PIANO;
        }

        @Override
        public void ejecutarPuntual(
                powerband.sintetizadores.ParametrosNota parametros) {}

        @Override
        public void liberarTodasLasNotas() {
        }
    }
}
