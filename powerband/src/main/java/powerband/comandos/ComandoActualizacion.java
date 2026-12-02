package powerband.comandos;

import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;

public final class ComandoActualizacion extends ComandoSostenido {

    public ComandoActualizacion(Sintetizador destino,
                                String identificadorAccion,
                                ParametrosNota parametrosNota) {
        super(destino, TipoAccion.ACTUALIZACION,
                identificadorAccion, parametrosNota);
    }

}
