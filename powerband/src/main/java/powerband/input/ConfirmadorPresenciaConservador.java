package powerband.input;

import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;

public final class ConfirmadorPresenciaConservador
        implements ConfirmadorPresenciaTableta {

    @Override
    public ResultadoVerificacionTableta verificar(
            IdentidadTabletaJPen identidad) {
        LoggerPowerBand.getInstance().registrar(Log.info(
                "Verificacion Raw Input no disponible para tableta "
                        + identidad.identificadorPublico(),
                OrigenLog.INPUT));
        return ResultadoVerificacionTableta.ERROR_VERIFICACION;
    }
}
