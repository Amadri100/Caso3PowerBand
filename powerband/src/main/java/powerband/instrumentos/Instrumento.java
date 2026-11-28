package powerband.instrumentos;

import java.util.List;
import java.util.Objects;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.comandos.ComandoReconstruido;
import powerband.comandos.TipoAccion;
import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.sintetizadores.Sintetizador;

public abstract class Instrumento {

    private Sintetizador sintetizador;
    private final BusComandos busComandos;

    protected Instrumento() {
        this((Sintetizador) null, new BusComandos());
    }

    protected Instrumento(Sintetizador sintetizador) {
        this(sintetizador, new BusComandos());
    }

    protected Instrumento(BusComandos busComandos) {
        this((Sintetizador) null, busComandos);
    }

    protected Instrumento(Sintetizador sintetizador, BusComandos busComandos) {
        this.sintetizador = sintetizador;
        this.busComandos = Objects.requireNonNull(busComandos, "busComandos");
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
        return anterior;
    }

    public void asignarSintetizador(Sintetizador nuevoSintetizador) {
        reemplazarSintetizador(nuevoSintetizador);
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
