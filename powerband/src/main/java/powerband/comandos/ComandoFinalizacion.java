package powerband.comandos;

import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;

public final class ComandoFinalizacion extends ComandoSostenido {

    public ComandoFinalizacion(Sintetizador destino,
                               String identificadorAccion,
                               ParametrosNota parametrosNota) {
        super(destino, TipoAccion.FINALIZACION,
                identificadorAccion, parametrosNota);
    }

}
