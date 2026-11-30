package powerband.input;

import java.util.List;
import java.util.Objects;

import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;
import powerband.util.Constantes;

public final class ConfirmadorPresenciaRawInputWindows
        implements ConfirmadorPresenciaTableta {

    private final ProveedorIdentidadesRawInput proveedor;
    private final CorrelacionadorTableta correlacionador;
    private final EsperaVerificacion espera;

    public ConfirmadorPresenciaRawInputWindows(
            ProveedorIdentidadesRawInput proveedor,
            CorrelacionadorTableta correlacionador) {
        this(proveedor, correlacionador, milisegundos ->
                Thread.sleep(milisegundos));
    }

    ConfirmadorPresenciaRawInputWindows(
            ProveedorIdentidadesRawInput proveedor,
            CorrelacionadorTableta correlacionador,
            EsperaVerificacion espera) {
        this.proveedor = Objects.requireNonNull(proveedor, "proveedor");
        this.correlacionador = Objects.requireNonNull(
                correlacionador, "correlacionador");
        this.espera = Objects.requireNonNull(espera, "espera");
    }

    @Override
    public ResultadoVerificacionTableta verificar(
            IdentidadTabletaJPen identidad) {
        ResultadoVerificacionTableta ultimo =
                ResultadoVerificacionTableta.ERROR_VERIFICACION;
        for (int intento = 1;
                intento <= Constantes.INTENTOS_VERIFICACION_TABLETA;
                intento++) {
            try {
                List<IdentidadTabletaRawInput> dispositivos =
                        proveedor.listarIdentidades();
                ultimo = correlacionador.correlacionar(
                        identidad, dispositivos);
                if (ultimo != ResultadoVerificacionTableta.NO_ENCONTRADA_CONFIRMADA) {
                    return ultimo;
                }
                if (intento < Constantes.INTENTOS_VERIFICACION_TABLETA) {
                    espera.esperar(
                            Constantes.INTERVALO_VERIFICACION_TABLETA_MS);
                }
            } catch (InterruptedException excepcion) {
                Thread.currentThread().interrupt();
                LoggerPowerBand.getInstance().registrar(Log.error(
                        "Verificacion Raw Input interrumpida",
                        OrigenLog.INPUT, excepcion));
                return ResultadoVerificacionTableta.ERROR_VERIFICACION;
            } catch (RuntimeException excepcion) {
                LoggerPowerBand.getInstance().registrar(Log.error(
                        "Error al verificar la tableta con Raw Input",
                        OrigenLog.INPUT, excepcion));
                return ResultadoVerificacionTableta.ERROR_VERIFICACION;
            }
        }
        return ultimo;
    }

    @FunctionalInterface
    interface EsperaVerificacion {
        void esperar(int milisegundos) throws InterruptedException;
    }
}
