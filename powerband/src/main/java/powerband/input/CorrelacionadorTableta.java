package powerband.input;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class CorrelacionadorTableta {

    public ResultadoVerificacionTableta correlacionar(
            IdentidadTabletaJPen identidadJPen,
            List<IdentidadTabletaRawInput> rawInput) {
        Objects.requireNonNull(identidadJPen, "identidadJPen");
        Objects.requireNonNull(rawInput, "rawInput");

        List<IdentidadTabletaRawInput> lapices = rawInput.stream()
                .filter(IdentidadTabletaRawInput::esLapiz)
                .toList();
        if (lapices.isEmpty()) {
            return ResultadoVerificacionTableta.NO_ENCONTRADA_CONFIRMADA;
        }

        List<IdentidadTabletaRawInput> porRuta = lapices.stream()
                .filter(raw -> identidadJPen.rutaHid() != null
                        && identidadJPen.rutaHid().equalsIgnoreCase(raw.rutaHid()))
                .toList();
        if (porRuta.size() == 1) {
            return ResultadoVerificacionTableta.CONECTADA;
        }

        List<IdentidadTabletaRawInput> porModelo = lapices.stream()
                .filter(raw -> identidadJPen.tieneModelo()
                        && Objects.equals(normalizar(identidadJPen.vid()),
                                normalizar(raw.vid()))
                        && Objects.equals(normalizar(identidadJPen.pid()),
                                normalizar(raw.pid())))
                .toList();
        if (porModelo.size() == 1) {
            IdentidadTabletaRawInput modelo = porModelo.get(0);
            if (modelo.numeroSerie() != null
                    && identidadJPen.identificadorFisico() != null
                    && identidadJPen.identificadorFisico().equals(
                            modelo.numeroSerie())) {
                return ResultadoVerificacionTableta.CONECTADA;
            }
            if (porRuta.isEmpty()
                    && identidadJPen.tieneModelo()
                    && identidadJPen.vid() != null) {
                return ResultadoVerificacionTableta.IDENTIDAD_AMBIGUA;
            }
            if (porRuta.isEmpty()) {
                return ResultadoVerificacionTableta.IDENTIDAD_AMBIGUA;
            }
        }
        if (porModelo.isEmpty()) {
            return ResultadoVerificacionTableta.NO_ENCONTRADA_CONFIRMADA;
        }
        return ResultadoVerificacionTableta.IDENTIDAD_AMBIGUA;
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        return valor.trim().toUpperCase(Locale.ROOT);
    }
}
