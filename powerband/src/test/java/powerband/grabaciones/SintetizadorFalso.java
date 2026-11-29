package powerband.grabaciones;

import java.util.ArrayList;
import java.util.List;

import powerband.comandos.TipoAccion;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;

final class SintetizadorFalso implements Sintetizador {

    private final IdSintetizador id;
    final List<Double> parametrosEjecutados = new ArrayList<>();
    final List<TipoAccion> accionesEjecutadas = new ArrayList<>();
    final List<double[]> parametrosPorEjecucion = new ArrayList<>();
    RuntimeException falloEjecucion;
    RuntimeException falloPuntual;
    RuntimeException falloFinalizacion;

    SintetizadorFalso(IdSintetizador id) {
        this.id = id;
    }

    @Override
    public IdSintetizador id() {
        return id;
    }

    @Override
    public void ejecutarPuntual(ParametrosNota parametros) {
        if (falloEjecucion != null) {
            throw falloEjecucion;
        }
        if (falloPuntual != null) {
            throw falloPuntual;
        }
        TipoAccion tipoAccion = TipoAccion.PUNTUAL;
        double[] parametrosArray = parametros.parametrosPuntuales();
        if (tipoAccion == TipoAccion.FINALIZACION
                && falloFinalizacion != null) {
            throw falloFinalizacion;
        }
        accionesEjecutadas.add(tipoAccion);
        parametrosPorEjecucion.add(parametrosArray.clone());
        parametrosEjecutados.add(parametrosArray[0]);
    }

    @Override
    public void iniciar(
            String voiceId, ParametrosNota parametros) {
        accionesEjecutadas.add(TipoAccion.INICIO);
        parametrosPorEjecucion.add(parametros.parametrosSostenidos());
        parametrosEjecutados.add((double) parametros.notaMidi());
    }

    @Override
    public void actualizar(String voiceId, ParametrosNota parametros) {
        accionesEjecutadas.add(TipoAccion.ACTUALIZACION);
        parametrosPorEjecucion.add(parametros.parametrosSostenidos());
        parametrosEjecutados.add((double) parametros.notaMidi());
    }

    @Override
    public void finalizar(String voiceId) {
        if (falloFinalizacion != null) {
            throw falloFinalizacion;
        }
        accionesEjecutadas.add(TipoAccion.FINALIZACION);
        parametrosPorEjecucion.add(new double[0]);
    }

    @Override
    public void liberarTodasLasNotas() {
    }
}
