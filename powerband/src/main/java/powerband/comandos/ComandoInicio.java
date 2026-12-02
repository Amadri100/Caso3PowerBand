package powerband.comandos;

import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;

public final class ComandoInicio extends ComandoSostenido {

    public ComandoInicio(Sintetizador destino, String identificadorAccion,
                         ParametrosNota parametrosNota) {
        super(destino, TipoAccion.INICIO,
                identificadorAccion, parametrosNota);
    }

}
