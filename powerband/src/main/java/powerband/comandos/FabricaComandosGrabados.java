package powerband.comandos;

import java.util.Objects;
import java.util.function.Function;

import powerband.archivos.ComandoGrabado;
import powerband.sintetizadores.IdSintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.sintetizadores.Sintetizador;

public final class FabricaComandosGrabados {

    private final Function<IdSintetizador, Sintetizador> resolver;

    public FabricaComandosGrabados(
            Function<IdSintetizador, Sintetizador> resolver) {
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    public Comando reconstruir(ComandoGrabado grabado) {
        Objects.requireNonNull(grabado, "grabado");
        //Obtener el sintetizador
        IdSintetizador idSintetizador = grabado.idSintetizador();
        Sintetizador destino = resolver.apply(idSintetizador);
        if (destino == null || destino.id() != idSintetizador) {
            throw new IllegalStateException(
                    "No se pudo resolver el sintetizador "
                            + idSintetizador);
        }

        if (grabado.tipoAccion() != TipoAccion.PUNTUAL
                && !grabado.formatoConVoz()) {
            throw new IllegalArgumentException(
                    "La grabación sostenida no identifica la voz");
        }
        String voz = "grabado-" + grabado.identificadorVoz();
        return switch (grabado.tipoAccion()) {
            case PUNTUAL ->
                    new ComandoPuntual(destino,
                            ParametrosNota.desdeParametrosPuntuales(grabado.parametros()));
            case INICIO ->
                    new ComandoInicio(destino,
                            voz,
                            ParametrosNota.desdeParametrosSostenidos(grabado.parametros()));
            case ACTUALIZACION ->
                    new ComandoActualizacion(destino,
                            voz,
                            ParametrosNota.desdeParametrosSostenidos(grabado.parametros()));
            case FINALIZACION ->
                    new ComandoFinalizacion(destino,
                            voz,
                            ParametrosNota.desdeParametrosSostenidos(grabado.parametros()));
        };
    }
}
