package powerband.comandos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import powerband.logging.LoggerPowerBand;
import powerband.logging.Log;
import powerband.logging.OrigenLog;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.Sintetizador;

public final class BusComandos {

    private final List<ObservadorComandos> observadores = new ArrayList<>();
    private final Map<ClaveVoz, ComandoSostenido> vocesActivas =
            new LinkedHashMap<>();

    private record ClaveVoz(IdSintetizador sintetizador, String voz) {
    }

    public synchronized List<ComandoSostenido> vocesActivas() {
        vocesActivas.values().removeIf(
                voz -> !voz.destino().tieneVoz(voz.identificador()));
        return List.copyOf(vocesActivas.values());
    }

    public synchronized void liberarVoces(Sintetizador sintetizador) {
        Objects.requireNonNull(sintetizador, "sintetizador");
        try {
            sintetizador.liberarTodasLasNotas();
        } finally {
            List<ComandoSostenido> liberadas = vocesActivas.values().stream()
                    .filter(voz -> voz.destino() == sintetizador
                            && !sintetizador.tieneVoz(voz.identificador()))
                    .toList();
            long momento = System.nanoTime();
            for (ComandoSostenido voz : liberadas) {
                publicar(new ComandoFinalizacion(sintetizador,
                        voz.identificador(), voz.parametrosNota()), momento);
            }
        }
    }

    public void registrarObservador(ObservadorComandos observador) {
        Objects.requireNonNull(observador, "observador");
        synchronized (observadores) {
            boolean yaRegistrado = observadores.stream()
                    .anyMatch(registrado -> registrado == observador);
            if (!yaRegistrado) {
                observadores.add(observador);
            }
        }
    }

    public void quitarObservador(ObservadorComandos observador) {
        Objects.requireNonNull(observador, "observador");
        synchronized (observadores) {
            observadores.removeIf(registrado -> registrado == observador);
        }
    }

    public synchronized void publicar(Comando comando, long momentoNanos) {
        Objects.requireNonNull(comando, "comando");

        if (comando instanceof ComandoSostenido sostenido) {
            ClaveVoz clave = new ClaveVoz(
                    sostenido.destino().id(), sostenido.identificador());
            if (sostenido.tipoAccion() == TipoAccion.FINALIZACION) {
                vocesActivas.remove(clave); //record hace el hash con los datos no con el objeto en si.
            } else {
                vocesActivas.put(clave, sostenido);
            }
        }
        List<ObservadorComandos> copiaObservadores;
        synchronized (observadores) {
            copiaObservadores = List.copyOf(observadores);
        }

        List<RuntimeException> fallos = new ArrayList<>();
        for (ObservadorComandos observador : copiaObservadores) {
            try {
                boolean procesado =
                        observador.comandoEnviado(comando, momentoNanos);
                if (!procesado) {
                    fallos.add(new IllegalStateException(
                            "El observador no pudo procesar el comando"));
                }
            } catch (RuntimeException fallo) {
                fallos.add(fallo);
            }
        }

        LoggerPowerBand logger = LoggerPowerBand.getInstance();
        for (RuntimeException fallo : fallos) {
            logger.registrar(Log.error("Fallo al notificar un comando a un observador: "
                    + fallo, OrigenLog.COMANDOS, fallo));
        }
    }
}
