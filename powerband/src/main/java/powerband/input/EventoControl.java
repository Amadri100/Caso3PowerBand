package powerband.input;

import java.util.Objects;

public record EventoControl(
        String dispositivoId,
        String componenteId,
        TipoComponenteControl tipo,
        double valor,
        boolean presionado,
        boolean movimiento) {

    public EventoControl {
        Objects.requireNonNull(dispositivoId, "dispositivoId");
        Objects.requireNonNull(componenteId, "componenteId");
        Objects.requireNonNull(tipo, "tipo");
        if (dispositivoId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador del mando no puede estar vacio");
        }
        if (componenteId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador del componente no puede estar vacio");
        }
        if (!Double.isFinite(valor)
                || valor < -1.0
                || valor > 1.0) {
            throw new IllegalArgumentException(
                    "El valor del componente debe estar entre -1 y 1");
        }
    }
}
