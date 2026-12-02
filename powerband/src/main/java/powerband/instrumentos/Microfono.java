package powerband.instrumentos;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.AjusteAmplitudGatillos;
import powerband.util.Constantes;

public class Microfono extends Instrumento {

    private final ScheduledExecutorService temporizador;
    private volatile ScheduledFuture<?> finalizacionPendiente;
    private int debugTemp = 1;
    private long generacionFinalizacion;
    private volatile boolean vozActiva;
    private volatile boolean silenciado;

    public Microfono() {
        this(null, new BusComandos());
    }

    public Microfono(Sintetizador sintetizador) {
        this(sintetizador, new BusComandos());
    }

    public Microfono(Sintetizador sintetizador, BusComandos busComandos) {
        this(new AjusteAmplitudGatillos(), sintetizador, busComandos);
    }

    public Microfono(AjusteAmplitudGatillos ajusteAmplitudGatillos,
                     Sintetizador sintetizador,
                     BusComandos busComandos) {
        super(Constantes.NOMBRE_MICROFONO, sintetizador, busComandos,
                ajusteAmplitudGatillos);
        this.temporizador = Executors.newSingleThreadScheduledExecutor(
                tarea -> {
                    Thread hilo = new Thread(tarea, "microfono-finalizacion");
                    hilo.setDaemon(true);
                    return hilo;
                });
    }

    public Microfono(Sintetizador sintetizador, BusComandos busComandos,
                     ScheduledExecutorService temporizador) {
        this(new AjusteAmplitudGatillos(), sintetizador, busComandos,
                temporizador);
    }

    public Microfono(AjusteAmplitudGatillos ajusteAmplitudGatillos,
                     Sintetizador sintetizador,
                     BusComandos busComandos,
                     ScheduledExecutorService temporizador) {
        super(Constantes.NOMBRE_MICROFONO, sintetizador, busComandos,
                ajusteAmplitudGatillos);
        if (temporizador == null) {
            throw new IllegalArgumentException(
                    "El temporizador del microfono no puede ser nulo");
        }
        this.temporizador = temporizador;
    }

    public synchronized Comando convertirFrecuencia(double frecuenciaHz,
                                                    double amplitud) {
        if (silenciado) {
            return null;
        }
        double amplitudEfectiva = normalizarAmplitud(amplitud);
        double notaMidiDouble = frecuenciaAMidi(frecuenciaHz);
        long notaRedondeada = Math.round(notaMidiDouble);
        if (!Double.isFinite(notaMidiDouble)
                || notaRedondeada < Constantes.NOTA_MIDI_MINIMA
                || notaRedondeada > Constantes.NOTA_MIDI_MAXIMA) {
            IllegalArgumentException fallo = new IllegalArgumentException(
                    "La frecuencia produce una nota MIDI fuera de rango: "
                            + notaMidiDouble);
            registrarError("No se pudo convertir el evento del microfono", fallo);
            throw fallo;
        }
        int notaMidi = (int) notaRedondeada;
        if (!comprobarSintetizador()) {
            return null;
        }
        cancelarFinalizacionPendiente();
        ParametrosNota parametros = new ParametrosNota(
                notaMidi, null, amplitudEfectiva);
        if (!vozActiva) {
            if (iniciarNota(
                    Constantes.VOICE_ID_MICROFONO, parametros)) {
                vozActiva = true;
                programarFinalizacion();
            }
            return null;
        }
        if (!notaActivaEsValida()) {
            vozActiva = false;
            return iniciarNuevaVoz(parametros);
        }
        actualizarNota(Constantes.VOICE_ID_MICROFONO, parametros);
        programarFinalizacion();
        return null;
    }

   /* public Comando procesarFrecuencia(double frecuenciaHz,
                                      double amplitud) {
        return convertirFrecuencia(frecuenciaHz, amplitud);
    }*/

    public double frecuenciaAMidi(double frecuenciaHz) {
        if (!Double.isFinite(frecuenciaHz) || frecuenciaHz <= 0.0) {
            throw new IllegalArgumentException(
                    "La frecuencia debe ser finita y mayor que cero");
        }
        return 69.0 + Constantes.SEMITONOS_POR_OCTAVA * (
                Math.log(frecuenciaHz
                        / Constantes.FRECUENCIA_AFINACION_HZ)
                        / Math.log(2.0)); //ln
    }

    public double normalizarAmplitud(double amplitud) {
        if (!Double.isFinite(amplitud)) {
            IllegalArgumentException fallo = new IllegalArgumentException(
                            "La amplitud del microfono debe ser finita");
            registrarError("No se pudo convertir el evento del microfono", fallo);
            throw fallo;
        }
        double ajustada = Math.max(
                        Constantes.AMPLITUD_MINIMA_MICROFONO,
                        Math.min(Constantes.AMPLITUD_MAXIMA_MICROFONO,
                                amplitud + Constantes.INCREMENTO_AMPLITUD_MICROFONO));
        return Math.max(Constantes.AMPLITUD_MINIMA,
                        Math.min(Constantes.AMPLITUD_MAXIMA, ajustada));
    }

    public synchronized void procesarSilencio() {
        if (!vozActiva || finalizacionPendiente != null) {
            return;
        }
        programarFinalizacion();
    }

    private void programarFinalizacion() {
        cancelarFinalizacionPendiente();
        long generacion = generacionFinalizacion;
        finalizacionPendiente = temporizador.schedule(
                        () -> finalizarVozTrasEspera(generacion),
                        Constantes.TIEMPO_ESPERA_MICROFONO_MS,
                        TimeUnit.MILLISECONDS);
    }

    public synchronized boolean vozActiva() {
        return vozActiva;
    }

    public synchronized void finalizarVozTrasEspera() {
        cancelarFinalizacionPendiente();
        finalizarVozActiva();
    }

    private synchronized void finalizarVozTrasEspera(long generacion) {
        if (generacion != generacionFinalizacion) {
            return;
        }
        finalizarVozActiva();
    }

    private void finalizarVozActiva() {
        if (!vozActiva) {
            return;
        }
        try {
            if (notaActivaEsValida()) {
                finalizarNota(Constantes.VOICE_ID_MICROFONO);
            }
        } finally {
            vozActiva = false;
            finalizacionPendiente = null;
        }
    }

    public synchronized void establecerSilencio(boolean silenciado) {
        this.silenciado = silenciado;
        if (silenciado) {
            cancelarFinalizacionPendiente();
            if (vozActiva) {
                if (notaActivaEsValida()) {
                    finalizarNota(Constantes.VOICE_ID_MICROFONO);
                }
                vozActiva = false;
            }
        }
    }

    public synchronized boolean silenciado() {
        return silenciado;
    }

    @Override
    public synchronized void restablecerAFabrica() {
        cancelarFinalizacionPendiente();
        if (vozActiva) {
            finalizarNota(Constantes.VOICE_ID_MICROFONO);
        }
        vozActiva = false;
        super.restablecerAFabrica();
    }

    private Comando iniciarNuevaVoz(ParametrosNota parametros) {
        if (iniciarNota(Constantes.VOICE_ID_MICROFONO, parametros)) {
            vozActiva = true;
            programarFinalizacion();
        }
        return null;
    }

    private boolean notaActivaEsValida() {
        Sintetizador actual = sintetizador();
        return actual != null
                        && actual.tieneVoz(Constantes.VOICE_ID_MICROFONO);
    }

    private void cancelarFinalizacionPendiente() {
        generacionFinalizacion++;
        ScheduledFuture<?> pendiente = finalizacionPendiente;
        if (pendiente != null) {
            pendiente.cancel(false);
            finalizacionPendiente = null;
        }
    }
}
