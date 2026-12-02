package powerband.grabaciones;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;

import powerband.archivos.ArchivoRegistros;
import powerband.archivos.ComandoGrabado;
import powerband.comandos.Comando;
import powerband.comandos.ComandoInicio;
import powerband.comandos.ComandoSostenido;
import powerband.comandos.ObservadorComandos;
import powerband.comandos.TipoAccion;
import powerband.excepciones.ArchivoException;
import powerband.excepciones.ArgumentoInvalidoException;
import powerband.excepciones.EstadoInvalidoException;
import powerband.logging.LoggerPowerBand;
import powerband.logging.Log;
import powerband.logging.OrigenLog;
import powerband.util.Constantes;
import powerband.sintetizadores.IdSintetizador;

public final class Grabador implements ObservadorComandos {

    private static final long NANOS_POR_MILISEGUNDO = 1_000_000L;

    private final Path directorioGrabaciones;
    private final LongSupplier relojMonotonico;

    private final Object bloqueo = new Object();
    private boolean grabando;
    private long tiempoBaseNanos;
    private Path archivoSesionTemporal;
    private ArchivoRegistros<ComandoGrabado> archivoTemporal;
    private Exception falloGrabacion;
    private final Map<ClaveVoz, VozGrabada> voces = new LinkedHashMap<>();
    private long siguienteVoz;
    private long ultimoMomentoMillis;

    private record ClaveVoz(IdSintetizador sintetizador, String identificador) {
    }

    private record VozGrabada(long identificador, double[] parametros) {
    }

    public Grabador(Path directorioGrabaciones) {
        this(directorioGrabaciones, System::nanoTime);
    }

    public Grabador(Path directorioGrabaciones,
            LongSupplier relojMonotonico) {
        this.directorioGrabaciones = Objects.requireNonNull(
                directorioGrabaciones, "directorioGrabaciones")
                .toAbsolutePath().normalize();
        this.relojMonotonico = Objects.requireNonNull(
                relojMonotonico, "relojMonotonico");
    }

    public void iniciar() throws IOException {
        synchronized (bloqueo) {
            if (grabando) {
                throw EstadoInvalidoException.grabacionActiva();
            }

            Path temporal = null;
            try {
                Files.createDirectories(directorioGrabaciones);
                temporal = Files.createTempFile(
                        directorioGrabaciones,
                        "grabacion-", ".tmp");
                ArchivoRegistros<ComandoGrabado> archivo =
                        crearArchivoTemporal(temporal);
                if (archivo.cantidadRegistros() != 0) {
                    archivo.close();
                    throw ArchivoException.errorES(
                            temporal.toString(),
                            "iniciar una sesión temporal", null);
                }

                tiempoBaseNanos = relojMonotonico.getAsLong();
                archivoTemporal = archivo;
                archivoSesionTemporal = temporal;
                falloGrabacion = null;
                voces.clear();
                siguienteVoz = 1;
                ultimoMomentoMillis = 0;
                grabando = true;
            } catch (IOException excepcion) {
                if (temporal != null) {
                    eliminarTemporal(temporal, excepcion);
                }
                ArchivoException fallo = ArchivoException.errorES(
                        directorioGrabaciones.toString(),
                        "iniciar la grabación", excepcion);
                LoggerPowerBand.getInstance().registrar(Log.errorArchivo(
                        fallo.getMessage(),
                        directorioGrabaciones.toString(), OrigenLog.GRABACIONES, fallo));
                throw fallo;
            } catch (RuntimeException excepcion) {
                if (temporal != null) {
                    eliminarTemporal(temporal, excepcion);
                }
                LoggerPowerBand.getInstance().registrar(Log.errorArchivo(
                        excepcion.getMessage(),
                        directorioGrabaciones.toString(), OrigenLog.GRABACIONES, excepcion));
                throw excepcion;
            }
        }
    }

    public void iniciarConVoces(List<ComandoSostenido> activas) throws IOException {
        Objects.requireNonNull(activas, "activas");
        iniciar();
        synchronized (bloqueo) {
            try {
                for (ComandoSostenido voz : activas) {
                    ComandoInicio inicio = new ComandoInicio(
                            voz.destino(), voz.identificador(), voz.parametrosNota());
                    if (!comandoEnviado(inicio, tiempoBaseNanos)) {
                        throw new IllegalStateException(
                                "No se pudo capturar una voz activa al iniciar",
                                falloGrabacion);
                    }
                }
            } catch (RuntimeException fallo) {
                try {
                    detener();
                } catch (IOException | RuntimeException cierre) {
                    if (cierre != fallo && cierre != fallo.getCause()) {
                        fallo.addSuppressed(cierre);
                    }
                }
                eliminarTemporal(archivoSesionTemporal, fallo);
                archivoSesionTemporal = null;
                throw fallo;
            }
        }
    }

    public void detener() throws IOException {
        synchronized (bloqueo) {
            if (!grabando) {
                throw EstadoInvalidoException.grabacionInactiva();
            }

            if (falloGrabacion == null) {
                long transcurrido = relojMonotonico.getAsLong() - tiempoBaseNanos;
                if (transcurrido < 0) {
                    registrarFalloGrabacion(new IllegalStateException(
                            "El reloj retrocedió durante la grabación"));
                } else {
                    long momento = Math.max(ultimoMomentoMillis,
                            transcurrido / NANOS_POR_MILISEGUNDO);
                    for (Map.Entry<ClaveVoz, VozGrabada> entrada : voces.entrySet()) {
                        try {
                            escribir(new ComandoGrabado(momento,
                                    entrada.getKey().sintetizador(),
                                    TipoAccion.FINALIZACION,
                                    entrada.getValue().parametros(),
                                    entrada.getValue().identificador()));
                        } catch (IOException | RuntimeException excepcion) {
                            registrarFalloGrabacion(excepcion);
                            break;
                        }
                    }
                }
            }
            grabando = false;
            IOException falloCierre = null;
            try {
                archivoTemporal.close();
            } catch (IOException excepcion) {
                falloCierre = ArchivoException.errorES(
                        archivoSesionTemporal.toString(),
                        "cerrar la sesión de grabación", excepcion);
            }
            if (falloGrabacion != null) {
                if (falloCierre != null) {
                    falloGrabacion.addSuppressed(falloCierre);
                }
                if (falloGrabacion instanceof IOException excepcion) {
                    throw excepcion;
                }
                if (falloGrabacion instanceof RuntimeException excepcion) {
                    throw excepcion;
                }
                throw new IllegalStateException(
                        "Error inesperado durante la grabación",
                        falloGrabacion);
            }
            if (falloCierre != null) {
                throw falloCierre;
            }
        }
    }

    public boolean estaGrabando() {
        synchronized (bloqueo) {
            return grabando;
        }
    }

    public Path archivoSesionTemporal() {
        synchronized (bloqueo) {
            if (archivoSesionTemporal == null) {
                throw EstadoInvalidoException.grabacionInactiva();
            }
            return archivoSesionTemporal;
        }
    }

    public long cantidadComandos() throws IOException {
        synchronized (bloqueo) {
            if (archivoSesionTemporal == null) {
                throw EstadoInvalidoException.grabacionInactiva();
            }
            try (ArchivoRegistros<ComandoGrabado> archivo =
                    crearArchivoTemporal(archivoSesionTemporal)) {
                return archivo.cantidadRegistros();
            }
        }
    }

    //En este caso evita errores con excepciones para facilitar el manejo
    @Override
    public boolean comandoEnviado(Comando comando, long momentoNanos) {
        synchronized (bloqueo) {
            if (!grabando) {
                return false;
            }
            if (falloGrabacion != null) {
                return false;
            }
            if (comando == null) {
                ArgumentoInvalidoException fallo =
                        ArgumentoInvalidoException.comandoNulo();
                registrarFalloGrabacion(fallo);
                LoggerPowerBand.getInstance().registrar(Log.errorArchivo(
                        fallo.getMessage(),
                        archivoSesionTemporal.toString(), OrigenLog.GRABACIONES, fallo));
                return false;
            }

            long diferenciaNanos = momentoNanos - tiempoBaseNanos;
            if (diferenciaNanos < 0) {
                ArgumentoInvalidoException fallo =
                        ArgumentoInvalidoException.momentoAnterior();
                registrarFalloGrabacion(fallo);
                LoggerPowerBand.getInstance().registrar(Log.errorArchivo(
                        fallo.getMessage(),
                        archivoSesionTemporal.toString(), OrigenLog.GRABACIONES, fallo));
                return false;
            }

            try {
                long identificadorVoz = 0;
                ClaveVoz clave = null;
                if (comando.tipoAccion() != TipoAccion.PUNTUAL) {
                    if (!(comando instanceof ComandoSostenido sostenido)) {
                        throw new IllegalArgumentException(
                                "El comando sostenido no identifica su voz");
                    }
                    clave = new ClaveVoz(comando.destino().id(),
                            sostenido.identificador());
                    VozGrabada anterior = voces.get(clave);
                    if (comando.tipoAccion() == TipoAccion.INICIO) {
                        identificadorVoz = anterior == null
                                ? siguienteVoz++ : anterior.identificador();
                    } else if (anterior != null) {
                        identificadorVoz = anterior.identificador();
                    } else {
                        throw new IllegalStateException(
                                "No existe la voz grabada para " + comando.tipoAccion());
                    }
                }
                long momentoMillis = diferenciaNanos / NANOS_POR_MILISEGUNDO;
                ComandoGrabado registro = new ComandoGrabado(
                        momentoMillis,
                        comando.destino().id(),
                        comando.tipoAccion(),
                        comando.parametros(), identificadorVoz);
                escribir(registro);
                ultimoMomentoMillis = Math.max(ultimoMomentoMillis, momentoMillis);
                if (clave != null) {
                    if (comando.tipoAccion() == TipoAccion.FINALIZACION) {
                        voces.remove(clave);
                    } else {
                        voces.put(clave, new VozGrabada(
                                identificadorVoz, comando.parametros()));
                    }
                }
                return true;
            } catch (IOException excepcion) {
                ArchivoException fallo = ArchivoException.errorES(
                        archivoSesionTemporal.toString(),
                        "guardar un comando grabado", excepcion);
                registrarFalloGrabacion(fallo);
                LoggerPowerBand.getInstance().registrar(Log.errorArchivo(
                        fallo.getMessage(),
                        archivoSesionTemporal.toString(), OrigenLog.GRABACIONES, fallo));
                return false;
            } catch (RuntimeException excepcion) {
                registrarFalloGrabacion(excepcion);
                LoggerPowerBand.getInstance().registrar(Log.errorArchivo(
                        excepcion.getMessage(),
                        archivoSesionTemporal.toString(), OrigenLog.GRABACIONES, excepcion));
                return false;
            }
        }
    }

    private void registrarFalloGrabacion(Exception fallo) {
        if (falloGrabacion == null) {
            falloGrabacion = fallo;
        }
    }

    private void escribir(ComandoGrabado registro) throws IOException {
        long posicion = cantidadRegistrosSinValidar()
                * Constantes.TAMANO_COMANDO_GRABADO;
        archivoTemporal.escribir(posicion, registro);
    }

    private long cantidadRegistrosSinValidar() throws IOException {
        return archivoTemporal.cantidadRegistros();
    }

    private ArchivoRegistros<ComandoGrabado> crearArchivoTemporal(
            Path temporal) {
        return new ArchivoRegistros<>(
                temporal,
                Constantes.TAMANO_COMANDO_GRABADO,
                ComandoGrabado::desdeBytes,
                ComandoGrabado::serializar);
    }

    private void eliminarTemporal(Path temporal, Throwable fallo) {
        try {
            Files.deleteIfExists(temporal);
        } catch (IOException excepcionLimpieza) {
            fallo.addSuppressed(excepcionLimpieza);
        }
    }
}
