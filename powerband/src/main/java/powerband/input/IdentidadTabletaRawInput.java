package powerband.input;

import java.util.Locale;
import java.util.Objects;

public record IdentidadTabletaRawInput(
        String rutaHid,
        String numeroSerie,
        String vid,
        String pid,
        String nombreVisible,
        boolean esLapiz) {

    public IdentidadTabletaRawInput {
        rutaHid = rutaHid == null ? "" : rutaHid;
        numeroSerie = numeroSerie == null ? null : numeroSerie.trim();
        vid = normalizarHex(vid);
        pid = normalizarHex(pid);
        nombreVisible = nombreVisible == null ? "" : nombreVisible.trim();
        Objects.requireNonNull(rutaHid, "rutaHid");
    }

    private static String normalizarHex(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim().toUpperCase(Locale.ROOT);
    }
}
