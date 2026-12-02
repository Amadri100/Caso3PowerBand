package powerband.instrumentos;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.comandos.ComandoActualizacion;
import powerband.comandos.ComandoFinalizacion;
import powerband.comandos.ComandoInicio;
import powerband.comandos.ComandoPuntual;
import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.excepciones.ConstantesExcepciones;
import powerband.util.AjusteAmplitudGatillos;
import powerband.util.ConstantesNotas;

public abstract class Instrumento {
    private String nombre;
    private boolean advertenciaSinSintetizador;
    private Sintetizador sintetizador;
    private final BusComandos busComandos;
    private final AjusteAmplitudGatillos ajusteAmplitudGatillos;
    private final Map<String, ParametrosNota> vocesActivas =
            new ConcurrentHashMap<>();

    protected Instrumento(String nombre) {
        this(nombre, null, new BusComandos(),
                new AjusteAmplitudGatillos());
    }

    protected Instrumento(String nombre, Sintetizador sintetizador) {
        this(nombre, sintetizador, new BusComandos(),
                new AjusteAmplitudGatillos());
    }

    protected Instrumento(String nombre, Sintetizador sintetizador,
                         BusComandos busComandos) {
        this(nombre, sintetizador, busComandos,
                new AjusteAmplitudGatillos());
    }

    protected Instrumento(String nombre, Sintetizador sintetizador,
                          BusComandos busComandos,
                          AjusteAmplitudGatillos ajusteAmplitudGatillos) {
        Objects.requireNonNull(nombre, "nombre");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del instrumento no puede estar vacio");
        }
        this.nombre = nombre;
        this.sintetizador = sintetizador;
        this.busComandos = Objects.requireNonNull(busComandos, "busComandos");
        this.ajusteAmplitudGatillos = Objects.requireNonNull(
                ajusteAmplitudGatillos, "ajusteAmplitudGatillos");
        this.ajusteAmplitudGatillos.agregarObservador(
                this::actualizarVocesPorGatillos);
    }

    public String nombre() {
        return nombre;
    }

    public synchronized boolean tieneSintetizador() {
        return sintetizador != null;
    }

    public synchronized Sintetizador sintetizador() {
        return sintetizador;
    }

    public synchronized Sintetizador reemplazarSintetizador(
            Sintetizador nuevoSintetizador) {
        Sintetizador anterior = sintetizador;
        if (anterior != nuevoSintetizador) {
            vocesActivas.clear();
        }
        sintetizador = nuevoSintetizador;
        if (nuevoSintetizador != null) {
            advertenciaSinSintetizador = false;
        }
        return anterior;
    }

    public synchronized void retirarSintetizador(
            Sintetizador sintetizadorRetirar) {
        Objects.requireNonNull(sintetizadorRetirar, "sintetizadorRetirar");
        if (sintetizador == sintetizadorRetirar) {
            sintetizador = null;
            vocesActivas.clear();
        }
    }

    public void retirarSintetizador() {
        sintetizador = null;
        vocesActivas.clear();
    }

    public synchronized boolean asignarSintetizador(
            Sintetizador nuevoSintetizador) {
        if (nuevoSintetizador == null) {
            return false;
        }
        if (sintetizador == nuevoSintetizador) {
            return true;
        }
        vocesActivas.clear();
        sintetizador = nuevoSintetizador;
        advertenciaSinSintetizador = false;
        return true;
    }

    public void restablecerAFabrica() {
        RuntimeException falloPrincipal = null;
        Sintetizador anterior;
        synchronized (this) {
            anterior = sintetizador;
            sintetizador = null;
            advertenciaSinSintetizador = false;
            vocesActivas.clear();
        }
        if (anterior != null) {
            try {
                busComandos.liberarVoces(anterior);
            } catch (RuntimeException fallo) {
                falloPrincipal = fallo;
            }
        }
        if (falloPrincipal != null) {
            registrarError(
                    ConstantesExcepciones.MSG_RESTAURACION_INSTRUMENTO
                            + " " + nombre,
                    falloPrincipal);
            throw falloPrincipal;
        }
    }

    public BusComandos busComandos() {
        return busComandos;
    }

    protected AjusteAmplitudGatillos ajusteAmplitudGatillos() {
        return ajusteAmplitudGatillos;
    }

    public boolean ejecutarNotaPuntual(ParametrosNota parametros) {
        if (!comprobarSintetizador()) {
            return false;
        }
        Objects.requireNonNull(parametros, "parametros");
        if (parametros.duracionMs() == null) {
            throw new IllegalArgumentException(
                    "Una nota puntual requiere duración");
        }
        Comando comando = new ComandoPuntual(
                sintetizador(), parametros);
        enviarComando(comando);
        return true;
    }

    public boolean iniciarNota(String voiceId, ParametrosNota parametros) {
        if (!comprobarSintetizador()) {
            return false;
        }
        if (!validarVozParametros(voiceId, parametros)) {
            return false;
        }
        Comando comando = new ComandoInicio(
                sintetizador(), voiceId, parametros);
        enviarComando(comando);
        vocesActivas.put(voiceId, parametros);
        return true;
    }

    public boolean actualizarNota(String voiceId, ParametrosNota parametros) {
        if (!comprobarSintetizador()) {
            return false;
        }
        if (!validarVozParametros(voiceId, parametros)) {
            return false;
        }
        if (!sintetizador().tieneVoz(voiceId)) {
            registrarError(
                    "La voz sostenida " + voiceId
                            + " no existe en el instrumento " + nombre,
                    new IllegalStateException(
                            ConstantesExcepciones.MSG_VOZ_INEXISTENTE));
            return false;
        }
        Comando comando = new ComandoActualizacion(
                sintetizador(), voiceId, parametros);
        enviarComando(comando);
        vocesActivas.put(voiceId, parametros);
        return true;
    }

    public boolean finalizarNota(String voiceId) {
        if (!comprobarSintetizador()) {
            return false;
        }
        if (voiceId == null || voiceId.isBlank()) {
            throw new IllegalArgumentException(
                    ConstantesExcepciones.MSG_VOZ_INVALIDA);
        }
        if (!sintetizador().tieneVoz(voiceId)) {
            registrarError(
                    "La voz sostenida " + voiceId
                            + " no existe en el instrumento " + nombre,
                    new IllegalStateException(
                            ConstantesExcepciones.MSG_VOZ_INEXISTENTE));
            return false;
        }
        Comando comando = new ComandoFinalizacion(
                sintetizador(), voiceId,
                new ParametrosNota(ConstantesNotas.DO4));
        enviarComando(comando);
        vocesActivas.remove(voiceId);
        return true;
    }

    public boolean liberarNotas() {
        if (!comprobarSintetizador()) {
            return false;
        }
        try {
            busComandos.liberarVoces(sintetizador());
            vocesActivas.clear();
            return true;
        } catch (RuntimeException fallo) {
            registrarError("No se pudieron liberar las notas sostenidas", fallo);
            return false;
        }
    }

    protected void actualizarAmplitudVocesActivas() {
        for (Map.Entry<String, ParametrosNota> entrada
                : Map.copyOf(vocesActivas).entrySet()) {
            actualizarNota(entrada.getKey(), entrada.getValue());
        }
    }

    private void actualizarVocesPorGatillos() {
        actualizarAmplitudVocesActivas();
    }

    private boolean validarVozParametros(
            String voiceId, ParametrosNota parametros) {
        if (voiceId == null || voiceId.isBlank()) {
            throw new IllegalArgumentException(
                    ConstantesExcepciones.MSG_VOZ_INVALIDA);
        }
        Objects.requireNonNull(parametros, "parametros");
        return true;
    }

    protected synchronized boolean comprobarSintetizador() {
        if (sintetizador != null) {
            return true;
        }
        if (!advertenciaSinSintetizador) {
            LoggerPowerBand.getInstance().registrar(
                    Log.info("El instrumento " + nombre()
                            + " no tiene sintetizador",
                            OrigenLog.INSTRUMENTOS));
            advertenciaSinSintetizador = true;
        }
        return false;
    }

    public void enviarComando(Comando comando) {
        Objects.requireNonNull(comando, "comando");
        try {
            synchronized (busComandos) {
                comando.ejecutar();
                busComandos.publicar(comando, System.nanoTime());
            }
        } catch (RuntimeException fallo) {
            registrarError("No se pudo ejecutar o publicar el comando "
                    + comando.getClass().getSimpleName(), fallo);
            throw fallo;
        }
    }

    protected void publicarComando(Comando comando) {
        enviarComando(comando);
    }

    protected void registrarError(String mensaje, RuntimeException excepcion) {
        LoggerPowerBand.getInstance().registrar(Log.error(
                mensaje + ": " + excepcion, OrigenLog.INSTRUMENTOS, excepcion));
    }
}
