package powerband.instrumentos;

import java.util.List;
import java.util.Objects;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.comandos.ComandoActualizacion;
import powerband.comandos.ComandoFinalizacion;
import powerband.comandos.ComandoInicio;
import powerband.comandos.ComandoPuntual;
import powerband.comandos.ComandoReconstruido;
import powerband.comandos.TipoAccion;
import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;

public abstract class Instrumento {
    private String nombre;
    private boolean advertenciaSinSintetizador;
    private Sintetizador sintetizador;
    private final BusComandos busComandos;

    protected Instrumento(String nombre) {
        this(nombre, null, new BusComandos());
    }

    protected Instrumento(String nombre, Sintetizador sintetizador) {
        this(nombre, sintetizador, new BusComandos());
    }

    protected Instrumento(String nombre, Sintetizador sintetizador,
                         BusComandos busComandos) {
        Objects.requireNonNull(nombre, "nombre");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del instrumento no puede estar vacio");
        }
        this.nombre = nombre;
        this.sintetizador = sintetizador;
        this.busComandos = Objects.requireNonNull(busComandos, "busComandos");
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

    public synchronized Sintetizador obtenerSintetizador() {
        return sintetizador;
    }

    public synchronized Sintetizador reemplazarSintetizador(
            Sintetizador nuevoSintetizador) {
        Sintetizador anterior = sintetizador;
        sintetizador = nuevoSintetizador;
        if (nuevoSintetizador != null) {
            advertenciaSinSintetizador = false;
        }
        return anterior;
    }

    public void cambiarSintetizador(Sintetizador nuevoSintetizador) {
        reemplazarSintetizador(nuevoSintetizador);
    }

    public synchronized void retirarSintetizador(
            Sintetizador sintetizadorRetirar) {
        Objects.requireNonNull(sintetizadorRetirar, "sintetizadorRetirar");
        if (sintetizador == sintetizadorRetirar) {
            sintetizador = null;
        }
    }

    public void retirarSintetizador() {
        sintetizador = null;
    }

    public synchronized boolean asignarSintetizador(
            Sintetizador nuevoSintetizador) {
        if (nuevoSintetizador == null) {
            return false;
        }
        if (sintetizador == nuevoSintetizador) {
            return true;
        }
        sintetizador = nuevoSintetizador;
        advertenciaSinSintetizador = false;
        return true;
    }

    @Deprecated
    public synchronized void agregarSintetizador(
            Sintetizador nuevoSintetizador) {
        reemplazarSintetizador(nuevoSintetizador);
    }

    @Deprecated
    public synchronized void reemplazarSintetizadores(
            List<? extends Sintetizador> nuevosSintetizadores) {
        Objects.requireNonNull(nuevosSintetizadores, "nuevosSintetizadores");
        sintetizador = nuevosSintetizadores.isEmpty()
                ? null
                : nuevosSintetizadores.get(0);
    }

    @Deprecated
    public synchronized List<Sintetizador> sintetizadores() {
        return sintetizador == null ? List.of() : List.of(sintetizador);
    }

    public BusComandos busComandos() {
        return busComandos;
    }

    public boolean ejecutarNotaPuntual(ParametrosNota parametros) {
        Objects.requireNonNull(parametros, "parametros");
        if (!comprobarSintetizador()) {
            return false;
        }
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
        if (!validarVozParametros(voiceId, parametros)) {
            return false;
        }
        if (!comprobarSintetizador()) {
            return false;
        }
        Comando comando = new ComandoInicio(
                sintetizador(), voiceId, parametros);
        enviarComando(comando);
        return true;
    }

    public boolean actualizarNota(String voiceId, ParametrosNota parametros) {
        if (!validarVozParametros(voiceId, parametros)) {
            return false;
        }
        if (!comprobarSintetizador()) {
            return false;
        }
        Comando comando = new ComandoActualizacion(
                sintetizador(), voiceId, parametros);
        enviarComando(comando);
        return true;
    }

    public boolean finalizarNota(String voiceId) {
        if (voiceId == null || voiceId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador de voz no puede estar vacio");
        }
        if (!comprobarSintetizador()) {
            return false;
        }
        Comando comando = new ComandoFinalizacion(
                sintetizador(), voiceId,
                new ParametrosNota(60));
        enviarComando(comando);
        return true;
    }

    public boolean liberarNotas() {
        if (!comprobarSintetizador()) {
            return false;
        }
        try {
            sintetizador().liberarTodasLasNotas();
            return true;
        } catch (RuntimeException fallo) {
            registrarError("No se pudieron liberar las notas sostenidas", fallo);
            return false;
        }
    }

    private boolean validarVozParametros(
            String voiceId, ParametrosNota parametros) {
        if (voiceId == null || voiceId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador de voz no puede estar vacio");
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

    public void enviarAccion(TipoAccion tipoAccion, double... parametros) {
        Sintetizador destino = sintetizador();
        if (destino == null) {
            throw new IllegalStateException(
                    "El instrumento no tiene un sintetizador asignado");
        }
        Comando comando = new ComandoReconstruido(
                destino, tipoAccion, parametros);
        enviarComando(comando);
    }

    public void ejecutarAccion(TipoAccion tipoAccion, double... parametros) {
        enviarAccion(tipoAccion, parametros);
    }

    public void enviarComando(Comando comando) {
        Objects.requireNonNull(comando, "comando");
        comando.ejecutar();
        busComandos.publicar(comando, System.nanoTime());
    }

    protected void publicarComando(Comando comando) {
        enviarComando(comando);
    }

    protected void registrarError(String mensaje, RuntimeException excepcion) {
        LoggerPowerBand.getInstance().registrar(Log.error(
                mensaje + ": " + excepcion, OrigenLog.INSTRUMENTOS, excepcion));
    }
}
