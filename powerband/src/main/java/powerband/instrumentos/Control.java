package powerband.instrumentos;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.comandos.ComandoPuntual;
import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.util.Constantes;

public class Control extends Instrumento {

    public Control() {
        super(Constantes.NOMBRE_CONTROL);
    }

    public Control(Sintetizador sintetizador) {
        super(Constantes.NOMBRE_CONTROL, sintetizador);
    }

    public Control(Sintetizador sintetizador, BusComandos busComandos) {
        super(Constantes.NOMBRE_CONTROL, sintetizador, busComandos);
    }

    public Comando convertirEvento(double eje, double valor) {
        if (!Double.isFinite(eje) || !Double.isFinite(valor)) {
            throw new IllegalArgumentException(
                    "El evento del control debe contener valores finitos");
        }
        validarValorNormalizado("eje", eje);
        validarValorNormalizado("valor", valor);
        if (!comprobarSintetizador()) {
            return null;
        }
        int nota = (int) Math.round(
                eje * Constantes.NOTA_MIDI_MAXIMA);
        int duracionMs = Math.max(
                Constantes.DURACION_MINIMA_MS,
                (int) Math.round(
                        valor * Constantes.DURACION_MAXIMA_CONTROL_MS));
        ParametrosNota parametros = new ParametrosNota(nota, duracionMs);
        Sintetizador destino = sintetizador();
        Comando comando = new ComandoPuntual(
                destino, parametros);
        enviarComando(comando);
        return comando;
    }

    public Comando procesarEvento(double eje, double valor) {
        return convertirEvento(eje, valor);
    }

    public Comando procesarEvento(EventoControl evento) {
        if (evento == null) {
            throw new IllegalArgumentException(
                    "El evento del control no puede ser nulo");
        }
        if (evento.tipo() == TipoComponenteControl.DESCONOCIDO) {
            registrarError(
                    "Componente de control desconocido",
                    new IllegalArgumentException(
                            "Componente desconocido: " + evento.componenteId()));
            return null;
        }
        return null;
    }

    private static void validarValorNormalizado(
            String nombre, double valor) {
        if (valor < Constantes.VALOR_MUSICAL_MINIMO
                || valor > Constantes.VALOR_MUSICAL_MAXIMO) {
            throw new IllegalArgumentException(
                    "El " + nombre + " del control debe estar entre 0 y 1");
        }
    }
}
