package powerband.controlador;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import powerband.util.DispositivoEntrada;

public record ResultadoActualizacionDispositivos(
        Map<String, List<DispositivoEntrada>> dispositivos,
        Map<String, RuntimeException> fallos) {

    public ResultadoActualizacionDispositivos {
        Objects.requireNonNull(dispositivos, "dispositivos");
        Objects.requireNonNull(fallos, "fallos");
        dispositivos = dispositivos.entrySet().stream().collect(
                java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, entrada -> List.copyOf(entrada.getValue())));
        fallos = Map.copyOf(fallos);
    }
}
