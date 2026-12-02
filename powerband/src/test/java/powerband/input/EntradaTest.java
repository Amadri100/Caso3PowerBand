package powerband.input;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import powerband.logging.LoggerPowerBand;
import powerband.util.Configuraciones;
import powerband.util.Constantes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntradaTest {

    @TempDir
    Path carpetaTemporal;

    @BeforeEach
    void configurarLogger() {
        LoggerPowerBand.cambiarPath(carpetaTemporal);
    }

    @Test
    void normalizaUnValorEntreRangosMusicales() {
        double resultado = NormalizadorEntrada.normalizar(
                50.0, 0.0, 100.0, 0.0, 1.0);

        assertEquals(0.5, resultado);
        assertThrows(IllegalArgumentException.class,
                () -> NormalizadorEntrada.normalizar(
                        101.0, 0.0, 100.0, 0.0, 1.0));
    }

    @Test
    void iniciaYDetieneCadaEntradaIndependientemente() throws Exception {
        EntradaDePrueba primera = new EntradaDePrueba("primera", null);
        EntradaDePrueba segunda = new EntradaDePrueba("segunda", null);

        primera.iniciar();
        segunda.iniciar();
        try {
            assertTrue(primera.esperarInicio());
            assertTrue(segunda.esperarInicio());
            primera.detener();

            assertFalse(primera.estaActiva());
            assertTrue(segunda.estaActiva());
            assertEquals(1, primera.recursosLiberados.get());
            assertTrue(primera.esperarFinalizacion());
        } finally {
            primera.detener();
            segunda.detener();

        }
        assertFalse(segunda.estaActiva());
        assertEquals(1, segunda.recursosLiberados.get());
        primera.close();
        segunda.close();
    }

    @Test
    void rechazaValoresFueraDeRango() {
        EntradaDePrueba entrada = new EntradaDePrueba("prueba");

        assertThrows(IllegalArgumentException.class,
                () -> entrada.validarPublico(2.0, 0.0, 1.0));
        entrada.close();
    }

    @Test
    void desconexionActivaSoloLaEntradaAfectada() throws Exception {
        AtomicInteger notificaciones = new AtomicInteger();
        EntradaDePrueba afectada = new EntradaDePrueba(
                "afectada", notificaciones, null);
        EntradaDePrueba operativa = new EntradaDePrueba("operativa", null);

        afectada.iniciar();
        operativa.iniciar();
        try {
            assertTrue(afectada.esperarInicio());
            assertTrue(operativa.esperarInicio());
            afectada.desconectar("simulada");

            assertFalse(afectada.estaActiva());
            assertTrue(operativa.estaActiva());
            assertEquals(1, notificaciones.get());
            assertEquals(1, afectada.recursosLiberados.get());
            assertTrue(Files.readString(
                    carpetaTemporal.resolve("powerband.log"))
                    .contains("Desconexion de entrada afectada: simulada"));
        } finally {
            afectada.detener();
            operativa.detener();
            afectada.close();
            operativa.close();
        }
    }

    @Test
    void conservaLaCausaOriginalAlPropagarUnaDesconexion()
            throws Exception {
        RuntimeException causaOriginal =
                new IllegalStateException("fallo de captura");
        AtomicReference<Throwable> causaNotificada =
                new AtomicReference<>();
        CountDownLatch notificacion = new CountDownLatch(1);
        EntradaConFallo entrada = new EntradaConFallo(causaOriginal);
        entrada.registrarObservadorDesconexion(
                (origen, motivo, causa) -> {
                    causaNotificada.set(causa);
                    notificacion.countDown();
                });

        entrada.iniciar();

        assertTrue(notificacion.await(1, TimeUnit.SECONDS));
        assertSame(causaOriginal, causaNotificada.get());
        entrada.close();
    }

    @Test
    void notificaLosObservadoresAunqueFalleElLogYUnCallback() throws Exception {
        EntradaDePrueba entrada = new EntradaDePrueba("prueba");
        RuntimeException causa = new IllegalStateException("fallo de captura");
        AtomicReference<Throwable> causaRecibida = new AtomicReference<>();
        entrada.registrarObservadorDesconexion((origen, motivo, fallo) ->
                causaRecibida.set(fallo));
        Path rutaInvalida = Files.createFile(carpetaTemporal.resolve("archivo"));
        LoggerPowerBand.cambiarPath(rutaInvalida);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        PrintStream anterior = System.err;
        try (PrintStream captura = new PrintStream(salida, true, StandardCharsets.UTF_8)) {
            System.setErr(captura);
            entrada.desconectar("simulada", causa);
        } finally {
            System.setErr(anterior);
            LoggerPowerBand.cambiarPath(carpetaTemporal);
        }

        assertSame(causa, causaRecibida.get());
        String errores = salida.toString(StandardCharsets.UTF_8);
        assertTrue(errores.contains("No se pudo escribir el log"));
        assertTrue(errores.contains("Desconexion de entrada prueba: simulada"));
        entrada.close();
    }

    @Test
    void notificaDesconexionSinExcepcionCuandoFallaElLog() throws Exception {
        EntradaDePrueba entrada = new EntradaDePrueba("control");
        AtomicInteger avisos = new AtomicInteger();
        entrada.registrarObservadorDesconexion((origen, motivo, causa) ->
                avisos.incrementAndGet());
        LoggerPowerBand.cambiarPath(Files.createFile(carpetaTemporal.resolve("archivo")));
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        PrintStream anterior = System.err;
        try (PrintStream captura = new PrintStream(salida, true, StandardCharsets.UTF_8)) {
            System.setErr(captura);
            entrada.desconectar("el control dejo de responder");
        } finally {
            System.setErr(anterior);
            LoggerPowerBand.cambiarPath(carpetaTemporal);
        }
        assertEquals(1, avisos.get());
        assertTrue(salida.toString(StandardCharsets.UTF_8).contains("No se pudo escribir el log"));
        entrada.close();
    }

    @Test
    void entradaMicrofonoLimitaAmplitudSinSuperarla() {
        assertEquals(0.75,
                EntradaMicrofono.normalizarAmplitud(0.4), 0.0001);
        assertEquals(1.0,
                EntradaMicrofono.normalizarAmplitud(1.5), 0.0001);
        assertThrows(IllegalArgumentException.class,
                () -> EntradaMicrofono.normalizarAmplitud(
                        Double.NaN));
    }

    @Test
    void microfonoIgnoraAmplitudBajoUmbralConfigurado() {
        Configuraciones configuraciones = Configuraciones.getInstance();
        Object umbralAnterior = configuraciones.getOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO);
        AtomicInteger eventos = new AtomicInteger();
        EntradaMicrofono entrada = new EntradaMicrofono(
                null,
                (frecuencia, amplitud) -> eventos.incrementAndGet(),
                null);
        try {
            configuraciones.setOpcion(
                    Constantes.OPCION_UMBRAL_MICROFONO, 0.2);

            entrada.procesarFrecuencia(440.0, 0.19);
            entrada.procesarFrecuencia(440.0, 0.2);
            entrada.procesarFrecuencia(440.0, 0.21);

            configuraciones.setOpcion(
                    Constantes.OPCION_UMBRAL_MICROFONO, 0.3);

            entrada.procesarFrecuencia(440.0, 0.29);
            entrada.procesarFrecuencia(440.0, 0.3);

            assertEquals(3, eventos.get());
        } finally {
            entrada.close();
            configuraciones.setOpcion(
                    Constantes.OPCION_UMBRAL_MICROFONO,
                    umbralAnterior);
        }
    }

    @Test
    void inspeccionaLaDeteccionEnLaEntradaSinUsarElInstrumento() {
        Configuraciones configuraciones = Configuraciones.getInstance();
        Object umbralAnterior = configuraciones.getOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO);
        AtomicInteger eventosAceptados = new AtomicInteger();
        AtomicReference<Double> frecuenciaAceptada = new AtomicReference<>();
        EntradaMicrofono entrada = new EntradaMicrofono(
                null,
                (frecuencia, amplitud) -> {
                    frecuenciaAceptada.set(frecuencia);
                    eventosAceptados.incrementAndGet();
                },
                null);
        try {
            configuraciones.setOpcion(
                    Constantes.OPCION_UMBRAL_MICROFONO, 0.2);

            entrada.procesarResultadoDeteccion(440.0, true, 0.3);
            entrada.procesarResultadoDeteccion(440.0, false, 0.3);
            entrada.procesarResultadoDeteccion(440.0, true, 0.19);

            assertEquals(1, eventosAceptados.get());
            assertEquals(440.0, frecuenciaAceptada.get(), 0.0001);
        } finally {
            entrada.close();
            configuraciones.setOpcion(
                    Constantes.OPCION_UMBRAL_MICROFONO, umbralAnterior);
        }
    }

    @Test
    void microfonoSilenciadoNoPublicaNuevasNotas() {
        AtomicInteger eventos = new AtomicInteger();
        EntradaMicrofono entrada = new EntradaMicrofono(
                null,
                (frecuencia, amplitud) -> eventos.incrementAndGet(),
                null);

        entrada.establecerSilencio(true);
        entrada.procesarFrecuencia(440.0, 0.8);

        assertTrue(entrada.silenciado());
        assertEquals(0, eventos.get());
        entrada.close();
    }

    @Test
    void entradaMicrofonoRechazaYRegistraFrecuenciaFueraDeRango()
            throws Exception {
        EntradaMicrofono microfono = new EntradaMicrofono();

        assertThrows(IllegalArgumentException.class,
                () -> microfono.procesarFrecuencia(10.0, 0.5));

        String log = Files.readString(
                carpetaTemporal.resolve("powerband.log"));
        assertTrue(log.contains("[error]"));
        assertTrue(log.contains("frecuencia=10.0"));
        microfono.close();
    }

    @Test
    void excluyeTecladoYMouseYValidaPosicionDeTableta() {
        assertFalse(EntradaControl.esDispositivoValido("USB Keyboard"));
        assertFalse(EntradaControl.esDispositivoValido("Mouse"));
        assertTrue(EntradaControl.esDispositivoValido("Gamepad"));

        EntradaTableta tableta = new EntradaTableta();
        assertThrows(IllegalArgumentException.class,
                () -> tableta.normalizarPosicion(
                        Double.NEGATIVE_INFINITY, 0.0, 0.5));
        tableta.close();                
    }

    @Test
    void creaUnaMuestraTabletaNormalizadaDentroDelArea() {
        MuestraTableta muestra = MuestraTableta.desdeSuperficie(
                50.0, 25.0, 0.5, 100, 100);

        assertEquals(0.5, muestra.posicionX());
        assertEquals(0.25, muestra.posicionY());
        assertEquals(0.5, muestra.presion());
        assertThrows(IllegalArgumentException.class,
                () -> MuestraTableta.desdeSuperficie(
                        101.0, 25.0, 0.5, 100, 100));
        assertThrows(IllegalArgumentException.class,
                () -> MuestraTableta.desdeSuperficie(
                        50.0, 25.0, Double.NaN, 100, 100));
    }

    @Test
    void eventoControlConservaIdentidadDeMandoYComponente() {
        EventoControl evento = new EventoControl(
                "control:GAMEPAD:Mando",
                "control:button0",
                TipoComponenteControl.BOTON,
                1.0,
                true,
                false);

        assertEquals("control:GAMEPAD:Mando",
                evento.dispositivoId());
        assertEquals("control:button0",
                evento.componenteId());
        assertTrue(evento.presionado());
        assertFalse(evento.movimiento());
    }

    @Test
    void restablecerControlNoUsaPrimerMandoDisponible() {
        EntradaControl entrada = new EntradaControl();
        entrada.seleccionarDispositivo("control:GAMEPAD:Mando");
        entrada.restablecerAFabrica();

        assertNull(entrada.dispositivoSeleccionado());
        assertFalse(entrada.estaActiva());
        entrada.close();
    }

    @Test
    void restablecerAFabricaDetieneYLimpiaLaEntrada() {
        AtomicInteger recursos = new AtomicInteger();
        EntradaDePrueba entrada = new EntradaDePrueba(
                "prueba",
                new AtomicInteger(),
                new CountDownLatch(0)) {
            @Override
            protected void liberarRecursosEspecificos() {
                super.liberarRecursosEspecificos();
                recursos.incrementAndGet();
            }
        };

        entrada.iniciar();
        entrada.restablecerAFabrica();

        assertFalse(entrada.estaActiva());
        assertNull(entrada.dispositivoSeleccionado());
        assertTrue(recursos.get() >= 1);
        entrada.close();
    }

    private static class EntradaDePrueba extends Entrada {

        private final CountDownLatch inicio;
        private final CountDownLatch finalizacion = new CountDownLatch(1);
        private final AtomicInteger recursosLiberados = new AtomicInteger();

        EntradaDePrueba(String nombre) {
            super(nombre);
            inicio = new CountDownLatch(0);
        }

        EntradaDePrueba(String nombre,
                        AtomicInteger notificaciones,
                        CountDownLatch inicio) {
            super(nombre, entrada -> notificaciones.incrementAndGet());
            this.inicio = inicio == null
                    ? new CountDownLatch(1)
                    : inicio;
        }

        EntradaDePrueba(String nombre, CountDownLatch inicio) {
            super(nombre);
            this.inicio = inicio == null
                    ? new CountDownLatch(1)
                    : inicio;
        }

        boolean esperarInicio() throws InterruptedException {
            return inicio.await(1, TimeUnit.SECONDS);
        }

        boolean esperarFinalizacion() throws InterruptedException {
            return finalizacion.await(1, TimeUnit.SECONDS);
        }

        void validarPublico(double valor, double minimo, double maximo) {
            validarValor("valor", valor, minimo, maximo);
        }

        @Override
        protected void ejecutarCaptura() throws Exception {
            inicio.countDown();
            try {
                while (estaActiva()) {
                    Thread.sleep(50);
                }
            } finally {
                finalizacion.countDown();
            }
        }

        @Override
        protected void liberarRecursosEspecificos() {
            recursosLiberados.incrementAndGet();
        }
    }

    private static final class EntradaConFallo extends Entrada {

        private final RuntimeException fallo;

        private EntradaConFallo(RuntimeException fallo) {
            super("con-fallo");
            this.fallo = fallo;
        }

        @Override
        protected void ejecutarCaptura() {
            throw fallo;
        }
    }
}
