package powerband.controlador;

import java.util.Objects;

public record DetalleSesion(String nombre, long fechaEpochMillis) {

    public DetalleSesion {
        Objects.requireNonNull(nombre, "nombre");
    }
}
