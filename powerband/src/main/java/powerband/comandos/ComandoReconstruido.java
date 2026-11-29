package powerband.comandos;

import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;
import powerband.util.ConstantesNotas;

public final class ComandoReconstruido implements Comando {

    private final Comando comando;

    public ComandoReconstruido(Sintetizador destino,
                               TipoAccion tipoAccion,
                               double[] parametros) {
        if (destino == null) {
            throw new IllegalArgumentException("El destino no puede ser nulo");
        }
        if (tipoAccion == null) {
            throw new IllegalArgumentException("La accion no puede ser nula");
        }
        double[] datos = parametros == null
                ? new double[0]
                : parametros.clone();

        comando = switch (tipoAccion) {
            case PUNTUAL -> new ComandoPuntual(destino,
                    ParametrosNota.desdeParametrosPuntuales(datos));
            case INICIO -> new ComandoInicio(destino, "reconstruido",
                    ParametrosNota.desdeParametrosSostenidos(datos));
            case ACTUALIZACION -> new ComandoActualizacion(
                    destino, "reconstruido",
                    ParametrosNota.desdeParametrosSostenidos(datos));
            case FINALIZACION -> new ComandoFinalizacion(
                    destino, "reconstruido",
                    new ParametrosNota(ConstantesNotas.DO4));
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