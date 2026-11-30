package powerband.input;

import java.util.List;
import java.util.Objects;

public record ResultadoEnumeracionRawInput(
        EstadoEnumeracionRawInput estado,
        List<IdentidadTabletaRawInput> identidades) {

    public ResultadoEnumeracionRawInput {
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(identidades, "identidades");
        identidades = List.copyOf(identidades);
        if (estado == EstadoEnumeracionRawInput.ERROR_VERIFICACION
                && !identidades.isEmpty()) {
            throw new IllegalArgumentException(
                    "Un error de enumeracion no puede contener identidades");
        }
    }

    public static ResultadoEnumeracionRawInput validada(
            List<IdentidadTabletaRawInput> identidades) {
        return new ResultadoEnumeracionRawInput(
                EstadoEnumeracionRawInput.ENUMERACION_VALIDADA,
                identidades);
    }

    public static ResultadoEnumeracionRawInput error() {
        return new ResultadoEnumeracionRawInput(
                EstadoEnumeracionRawInput.ERROR_VERIFICACION,
                List.of());
    }
}
