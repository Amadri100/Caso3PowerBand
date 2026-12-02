package powerband.controlador;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import powerband.archivos.ValidacionesGenerales;
import powerband.comandos.BusComandos;
import powerband.grabaciones.ArchivosGrabacion;
import powerband.grabaciones.CargadorGrabaciones;
import powerband.grabaciones.FinalizadorGrabacion;
import powerband.grabaciones.GrabacionAbierta;
import powerband.grabaciones.Grabador;
import powerband.grabaciones.LimpiezaGrabacion;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.grabaciones.Reproductor;

final class ControladorGrabaciones {

    private final BusComandos busComandos;
    private final Grabador grabador;
    private final CargadorGrabaciones cargador;
    private final FinalizadorGrabacion finalizador;
    private final Reproductor reproductor;
    private final ArchivosGrabacion archivos;
    private volatile Thread hiloReproduccion;
    private boolean detencionPendiente;

    protected ControladorGrabaciones(
            BusComandos busComandos, Grabador grabador,
            CargadorGrabaciones cargador, FinalizadorGrabacion finalizador,
            Reproductor reproductor, ArchivosGrabacion archivos) {
        this.busComandos = Objects.requireNonNull(busComandos, "busComandos");
        this.grabador = Objects.requireNonNull(grabador, "grabador");
        this.cargador = Objects.requireNonNull(cargador, "cargador");
        this.finalizador = Objects.requireNonNull(finalizador, "finalizador");
        this.reproductor = Objects.requireNonNull(reproductor, "reproductor");
        this.archivos = Objects.requireNonNull(archivos, "archivos");
    }

    void iniciar() throws IOException {
        synchronized (busComandos) {
            grabador.iniciarConVoces(busComandos.vocesActivas());
            busComandos.registrarObservador(grabador);
        }
    }

    void finalizar(String nombre) throws IOException {
        synchronized (busComandos) {
            busComandos.quitarObservador(grabador);
            try {
                finalizador.finalizar(nombre);
            } catch (IOException | RuntimeException excepcion) {
                if (grabador.estaGrabando()) {
                    busComandos.registrarObservador(grabador);
                }
                throw excepcion;
            }
        }
    }

    protected List<DetalleSesion> listarDetallesSesiones() throws IOException {
        return cargador.listar().stream()
                .map(entrada -> new DetalleSesion(
                        entrada.nombre(), entrada.fechaEpochMillis()))
                .toList();
    }

    protected List<String> listarSesiones() throws IOException {
        return listarDetallesSesiones().stream()
                .map(DetalleSesion::nombre).toList();
    }

    protected List<String> buscarSesiones(String nombre) throws IOException {
        ValidacionesGenerales.validarNombre(nombre);
        return buscarDetallesSesiones(nombre).stream()
                .map(DetalleSesion::nombre).toList();
    }

    protected List<DetalleSesion> buscarDetallesSesiones(String nombre)
            throws IOException {
        ValidacionesGenerales.validarNombre(nombre);
        String filtro = nombre.toLowerCase(Locale.ROOT);
        return listarDetallesSesiones().stream()
                .filter(sesion -> sesion.nombre().toLowerCase(Locale.ROOT).contains(filtro))
                .toList();
    }

    protected Optional<GrabacionAbierta> abrir(String nombre) throws IOException {
        return cargador.abrir(nombre);
    }

    void iniciarReproduccion(
            String nombre, GrabacionAbierta grabacion, Consumer<Throwable> alFinalizar) {
        Thread hilo = new Thread(() -> {
            Throwable fallo = null;
            try {
                reproductor.reproducir(grabacion, () -> {
                    synchronized (this) {
                        if (detencionPendiente) {
                            reproductor.detener();
                        }
                    }
                });
            } catch (IOException | InterruptedException | RuntimeException | Error excepcion) {
                if (excepcion instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                fallo = excepcion;
            }
            try {
                alFinalizar.accept(fallo);
            } finally {
                synchronized (this) {
                    if (hiloReproduccion == Thread.currentThread()) {
                        hiloReproduccion = null;
                    }
                }
            }
        }, "reproduccion-" + nombre);
        hilo.setDaemon(true);
        synchronized (this) {
            detencionPendiente = false;
            hiloReproduccion = hilo;
        }
        try {
            hilo.start();
        } catch (RuntimeException | Error excepcion) {
            synchronized (this) {
                if (hiloReproduccion == hilo) {
                    hiloReproduccion = null;
                }
            }
            throw excepcion;
        }
    }

    boolean estaGrabando() {
        return grabador.estaGrabando();
    }

    boolean hayReproduccion() {
        return hiloReproduccion != null;
    }

    synchronized void finalizarReproduccion() {
        if (hiloReproduccion == Thread.currentThread()) {
            hiloReproduccion = null;
        }
    }

    synchronized boolean solicitarDetencionReproduccion() {
        if (hiloReproduccion == null) {
            return false;
        }
        detencionPendiente = true;
        reproductor.detener();
        return true;
    }

    protected Throwable abortarGrabacion(Throwable fallo, boolean grabando) {
        if (!grabando && !grabador.estaGrabando()) {
            return fallo;
        }
        busComandos.quitarObservador(grabador);
        Path archivoTemporal = null;
        try {
            archivoTemporal = grabador.archivoSesionTemporal();
        } catch (RuntimeException excepcion) {
            fallo = FallosControlador.agregar(
                    fallo, "No se pudo localizar el temporal de grabación", excepcion);
        }
        try {
            if (grabador.estaGrabando()) {
                grabador.detener();
            }
        } catch (IOException | RuntimeException excepcion) {
            fallo = FallosControlador.agregar(
                    fallo, "No se pudo detener la grabación al desconectar", excepcion);
        }
        if (archivoTemporal != null) {
            try {
                new LimpiezaGrabacion(archivoTemporal, archivos).limpiarExitosamente();
            } catch (IOException | RuntimeException excepcion) {
                fallo = FallosControlador.agregar(
                        fallo, "No se pudo limpiar el temporal de grabación", excepcion);
            }
        }
        return fallo;
    }

    protected Throwable detenerReproduccion(Throwable fallo) {
        try {
            reproductor.detener();
        } catch (RuntimeException excepcion) {
            fallo = FallosControlador.agregar(
                    fallo, "No se pudo detener la reproducción", excepcion);
        }
        boolean interrumpido = false;
        Thread hilo = hiloReproduccion;
        if (hilo != null && hilo != Thread.currentThread()) {
            if (hilo.isAlive()) {
                hilo.interrupt();
            }
            while (hilo.isAlive()) {
                try {
                    hilo.join();
                } catch (InterruptedException excepcion) {
                    LoggerPowerBand.getInstance().registrarExcepcionNoCapturada(
                            excepcion, OrigenLog.CONTROLADOR);
                    interrumpido = true;
                }
            }
        }
        if (interrumpido) {
            Thread.currentThread().interrupt();
            fallo = FallosControlador.agregar(
                    fallo, "Se interrumpió la espera de finalización de la reproducción",
                    new InterruptedException("La espera de reproducción fue interrumpida"));
        }
        return fallo;
    }
}
