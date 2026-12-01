package powerband.instrumentos;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.AjusteAmplitudGatillos;
import powerband.util.Constantes;

public class Tableta extends Instrumento {
    private volatile boolean vozActiva;

    public Tableta() {
        super(Constantes.NOMBRE_TABLETA);
    }

    public Tableta(Sintetizador sintetizador) {
        super(Constantes.NOMBRE_TABLETA, sintetizador);
    }

    public Tableta(Sintetizador sintetizador, BusComandos busComandos) {
        this(sintetizador, busComandos, new AjusteAmplitudGatillos());
    }

    public Tableta(Sintetizador sintetizador,
                   BusComandos busComandos,
                   AjusteAmplitudGatillos ajusteAmplitudGatillos) {
        super(Constantes.NOMBRE_TABLETA, sintetizador, busComandos,
                ajusteAmplitudGatillos);
    }

    public Comando convertirPosicion(double posicionX,
                                     double posicionY,
                                     double presion) {
        if (!Double.isFinite(posicionX)
                || !Double.isFinite(posicionY)
                || !Double.isFinite(presion)) {
            rechazarEvento("Los datos de tableta deben ser finitos");
        }
        validarNormalizado("posicionX", posicionX);
        validarNormalizado("posicionY", posicionY);
        validarNormalizado("presion", presion);
        int notaBase = (int) Math.round(
                posicionX * Constantes.NOTA_MIDI_MAXIMA);
        int incrementoY = (int) Math.round(
                posicionY * Constantes.INC_TABLETA_MIDI);
        int nota = Math.max(Constantes.NOTA_MIDI_MINIMA,
                Math.min(Constantes.NOTA_MIDI_MAXIMA,
                        notaBase + incrementoY));
        if (!comprobarSintetizador()) {
            return null;
        }
        ParametrosNota parametros = new ParametrosNota(
                nota, null, presion);
        if (!vozActiva) {
            if (iniciarNota(Constantes.VOICE_ID_TABLETA, parametros)) {
                vozActiva = true;
            }
            return null;
        }
        if (!notaActivaEsValida()) {
            vozActiva = false;
            if (iniciarNota(Constantes.VOICE_ID_TABLETA, parametros)) {
                vozActiva = true;
            }
            return null;
        }
        actualizarNota(Constantes.VOICE_ID_TABLETA, parametros);
        return null;
    }

    public Comando procesarPosicion(double posicionX,
                                    double posicionY,
                                    double presion) {
        return convertirPosicion(posicionX, posicionY, presion);
    }

    public boolean vozActiva() {
        return vozActiva;
    }

    public boolean finalizarVoz() {
        if (!vozActiva) {
            return false;
        }
        boolean finalizada = finalizarNota(Constantes.VOICE_ID_TABLETA);
        if (finalizada) {
            vozActiva = false;
        }
        return finalizada;
    }

    @Override
    public void restablecerAFabrica() {
        finalizarVoz();
        vozActiva = false;
        super.restablecerAFabrica();
    }

    private boolean notaActivaEsValida() {
        Sintetizador actual = sintetizador();
        return actual != null
                && actual.tieneVoz(Constantes.VOICE_ID_TABLETA);
    }

    private void validarNormalizado(String nombre, double valor) {
        if (valor < Constantes.VALOR_MUSICAL_MINIMO
                || valor > Constantes.VALOR_MUSICAL_MAXIMO) {
            rechazarEvento("El " + nombre
                    + " de la tableta debe estar entre 0 y 1");
        }
    }

    private void rechazarEvento(String mensaje) {
        IllegalArgumentException fallo = new IllegalArgumentException(mensaje);
        registrarError("No se pudo convertir el evento de la tableta", fallo);
        throw fallo;
    }
}
