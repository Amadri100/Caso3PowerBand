package powerband.comandos;

import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;

public final class ComandoReconstruido implements Comando {

    private final Comando comando;

    public ComandoReconstruido(Sintetizador destino,
                               TipoAccion tipoAccion,
                               ParametrosNota parametros) {
        if (destino == null) {
            throw new IllegalArgumentException("El destino no puede ser nulo");
        }
        if (tipoAccion == null) {
            throw new IllegalArgumentException("La accion no puede ser nula");
        }
        comando = switch (tipoAccion) {
            case PUNTUAL -> new ComandoPuntual(destino, parametros);
            case INICIO -> new ComandoInicio(destino, "reconstruido",
                    parametros);
            case ACTUALIZACION -> new ComandoActualizacion(
                    destino, "reconstruido", parametros);
            case FINALIZACION -> new ComandoFinalizacion(
                    destino, "reconstruido", parametros);
        };
    }

    @Override
    public void ejecutar() {
        comando.ejecutar();
    }

    @Override
    public Sintetizador destino() {
        return comando.destino();
    }

    @Override
    public TipoAccion tipoAccion() {
        return comando.tipoAccion();
    }

    @Override
    public double[] parametros() {
        return comando.parametros();
    }

    @Override
    public ParametrosNota parametrosNota() {
        return comando.parametrosNota();
    }
}