package powerband.grabaciones;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

import powerband.archivos.ComandoGrabado;
import powerband.comandos.Comando;
import powerband.comandos.ComandoActualizacion;
import powerband.comandos.ComandoInicio;
import powerband.comandos.ComandoSostenido;
import powerband.comandos.TipoAccion;
import powerband.sintetizadores.IdSintetizador;
import powerband.util.Constantes;

public final class Reproductor {

    private final Function<ComandoGrabado, Comando> reconstruir;
    private final LongSupplier relojMonotonico;
    private final EsperaReproduccion espera;
    private final Object bloqueoControl = new Object();
    private Thread hiloReproduccion;
    private Thread hiloEnEspera;
    private volatile boolean detencionSolicitada;

    public Reproductor(
            Function<ComandoGrabado, Comando> reconstruir,
            LongSupplier relojMonotonico,
            EsperaReproduccion espera) {
        this.reconstruir = Objects.requireNonNull(
                reconstruir, "reconstruir");
        this.relojMonotonico = Objects.requireNonNull(
                relojMonotonico, "relojMonotonico");
        this.espera = Objects.requireNonNull(espera, "espera");
    }

    public void reproducir(GrabacionAbierta grabacion)
            throws IOException, InterruptedException {
        reproducir(grabacion, () -> { });
    }

    public void reproducir(GrabacionAbierta grabacion, Runnable alIniciar)
            throws IOException, InterruptedException {
        Objects.requireNonNull(grabacion, "grabacion");
        Objects.requireNonNull(alIniciar, "alIniciar");
        try (GrabacionAbierta lectura = grabacion) {
            iniciarControl();
            try {
                alIniciar.run();
                reproducirLectura(lectura);
            } finally {
                terminarControl();
            }
        }
    }
    //Detiene el hilos
    public boolean detener() {
        Thread hiloAInterrumpir;
        synchronized (bloqueoControl) {
            if (hiloReproduccion == null) {
                return false;
            }
            detencionSolicitada = true;
            hiloAInterrumpir = hiloEnEspera;
        }
        if (hiloAInterrumpir != null) {
            hiloAInterrumpir.interrupt();
        }
        return true;
    }
    //Lee una grabacion abierta, 
    private void reproducirLectura(GrabacionAbierta lectura)
            throws IOException, InterruptedException {
        long inicioNanos = relojMonotonico.getAsLong();
        //Crea una cola 
        Deque<ComandoGrabado> buffer = new ArrayDeque<>(
                Constantes.CAPACIDAD_BUFFER_REPRODUCCION);
        Map<ClaveVoz, ComandoSostenido> notasActivas = new LinkedHashMap<>();
        String prefijo = "reproduccion:" + UUID.randomUUID() + ":";
        boolean finLectura = false;
        Throwable falloPrincipal = null;

        try {
            while (!finLectura || !buffer.isEmpty()) {
                if (detencionSolicitada) {
                    break;
                }
                //Agrega comandos al buffer si puede
                while (!finLectura && !detencionSolicitada
                        && buffer.size()
                                < Constantes.CAPACIDAD_BUFFER_REPRODUCCION) {
                    Optional<ComandoGrabado> siguiente =
                            lectura.siguienteComando();
                    if (siguiente.isEmpty()) {
                        finLectura = true;
                    } else {
                        buffer.addLast(siguiente.orElseThrow());
                    }
                }
                //Toma elementos del buffer
                while (!buffer.isEmpty()) {
                    if (detencionSolicitada) {
                        break;
                    }
                    ComandoGrabado grabado = buffer.removeFirst();
                    //Espera el momento para ejecutar el comando
                    if (!esperarHasta(inicioNanos,
                            convertirTiempoANanos(
                                    grabado.tiempoRelativoMillis()))) {
                        break;
                    }
                    //Si se pide detener para aqui
                    if (detencionSolicitada) {
                        break;
                    }
                    if (!grabado.formatoConVoz()
                            && grabado.tipoAccion() != TipoAccion.PUNTUAL) {
                        throw new IllegalArgumentException(
                                "La grabación antigua no identifica sus voces sostenidas");
                    }
                    Comando comando = Objects.requireNonNull(
                            reconstruir.apply(grabado),
                            "La reconstrucción devolvió null");
                    validarComandoSostenido(comando);
                    if (detencionSolicitada) {
                        break;
                    }
                    ClaveVoz clave = null;
                    if (comando.tipoAccion() != TipoAccion.PUNTUAL) {
                        if (!(comando instanceof ComandoSostenido sostenido)) {
                            throw new IllegalArgumentException(
                                    "El comando reconstruido no identifica su voz");
                        }
                        clave = new ClaveVoz(grabado.idSintetizador(),
                                grabado.identificadorVoz());
                        String id = prefijo + clave.sintetizador() + ":" + clave.voz();
                        comando = aislarVoz(sostenido, id);
                        if (comando.tipoAccion() == TipoAccion.INICIO) {
                            if (!notasActivas.containsKey(clave)
                                    && comando.destino().tieneVoz(id)) {
                                throw new IllegalStateException(
                                        "La voz de reproducción ya existe");
                            }
                            notasActivas.put(clave, (ComandoSostenido) comando);
                        } else if (!notasActivas.containsKey(clave)) {
                            throw new IllegalArgumentException(
                                    "La voz de reproducción no fue iniciada");
                        }
                    }
                    comando.ejecutar();
                    if (comando.tipoAccion() == TipoAccion.FINALIZACION) {
                        notasActivas.remove(clave);
                    }
                }
            }
        } catch (IOException | InterruptedException | RuntimeException
                | Error fallo) {
            falloPrincipal = fallo;
            throw fallo;
        } finally {
            RuntimeException falloFinalizacion =
                    finalizarNotasActivas(notasActivas);
            if (falloFinalizacion != null) {
                if (falloPrincipal == null) {
                    throw falloFinalizacion;
                }
                if (falloPrincipal != falloFinalizacion) {
                    falloPrincipal.addSuppressed(falloFinalizacion);
                }
            }
        }
    }

    private boolean esperarHasta(long inicioNanos, long plazoNanos)
            throws InterruptedException {
        while (true) {
            if (detencionSolicitada) {
                return false;
            }
            if (Thread.interrupted()) {
                throw new InterruptedException(
                        "La reproducción fue interrumpida");
            }
            long transcurridoNanos =
                    relojMonotonico.getAsLong() - inicioNanos;
            if (transcurridoNanos < 0) {
                throw new IllegalStateException(
                        "El reloj monotónico retrocedió durante la reproducción");
            }
            if (transcurridoNanos >= plazoNanos) {
                return true;
            }
            Thread hiloActual = Thread.currentThread();
            synchronized (bloqueoControl) {
                if (detencionSolicitada) {
                    return false;
                }
                hiloEnEspera = hiloActual;
            }
            try {
                //Hace que el programa espere, no utiliza sleep
                espera.esperar(plazoNanos - transcurridoNanos);
            } catch (InterruptedException excepcion) {
                if (detencionSolicitada) {
                    return false;
                }
                throw excepcion;
            } finally {
                synchronized (bloqueoControl) {
                    if (hiloEnEspera == hiloActual) {
                        hiloEnEspera = null;
                    }
                }
            }
        }
    }
    //Asigna el thread
    private void iniciarControl() {
        synchronized (bloqueoControl) {
            if (hiloReproduccion != null) {
                throw new IllegalStateException(
                        "Ya hay una reproducción en curso");
            }
            detencionSolicitada = false;
            hiloReproduccion = Thread.currentThread();
        }
    }
    //Termina los hilos
    private void terminarControl() {
        synchronized (bloqueoControl) {
            if (hiloReproduccion == Thread.currentThread()
                    && detencionSolicitada) {
                Thread.interrupted();
            }
            hiloEnEspera = null;
            hiloReproduccion = null;
            detencionSolicitada = false;
        }
    }
    
    private static void validarComandoSostenido(Comando comando) {
        if (comando.tipoAccion() == TipoAccion.INICIO
                && comando.parametros().length == 0) {
            throw new IllegalArgumentException(
                    "Un comando de inicio requiere identificar la nota");
        }
    }
    private record ClaveVoz(IdSintetizador sintetizador, long voz) {
    }

    private static ComandoSostenido aislarVoz(
            ComandoSostenido comando, String id) {
        return switch (comando.tipoAccion()) {
            case INICIO -> new ComandoInicio(
                    comando.destino(), id, comando.parametrosNota());
            case ACTUALIZACION -> new ComandoActualizacion(
                    comando.destino(), id, comando.parametrosNota());
            case FINALIZACION -> new powerband.comandos.ComandoFinalizacion(
                    comando.destino(), id, comando.parametrosNota());
            default -> throw new IllegalArgumentException(
                    "La acción no es sostenida");
        };
    }

    private static RuntimeException finalizarNotasActivas(
            Map<ClaveVoz, ComandoSostenido> notasActivas) {
        RuntimeException falloPrincipal = null;
        for (ComandoSostenido inicio : notasActivas.values()) {
            try {
                Comando finalizacion = new powerband.comandos.ComandoFinalizacion(
                        inicio.destino(), inicio.identificador(),
                        inicio.parametrosNota());
                finalizacion.ejecutar();
            } catch (RuntimeException fallo) {
                if (falloPrincipal == null) {
                    falloPrincipal = fallo;
                } else if (falloPrincipal != fallo) {
                    falloPrincipal.addSuppressed(fallo);
                }
            }
        }
        return falloPrincipal;
    }

    private static long convertirTiempoANanos(long tiempoRelativoMillis) {
        try {
            return Duration.ofMillis(tiempoRelativoMillis).toNanos();
        } catch (ArithmeticException excepcion) {
            throw new IllegalArgumentException(
                    "El tiempo relativo no puede representarse en nanosegundos: "
                            + tiempoRelativoMillis,
                    excepcion);
        }
    }
}
