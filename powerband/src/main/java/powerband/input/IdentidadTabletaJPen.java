package powerband.input;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//Representa los datos de una tableta especifica seleccionada
public record IdentidadTabletaJPen(
        String identificadorPublico,
        String identificadorFisico,
        String nombreVisible,
        String vid,
        String pid,
        String rutaHid) {

    private static final Pattern VID_PID = Pattern.compile(
            "(?i)(?:VID[_-]?|0x)([0-9A-F]{4}).*"
                    + "(?:PID[_-]?|0x)([0-9A-F]{4})");
    private static final Pattern VID_PID_PATH = Pattern.compile(
            "(?i)VID_([0-9A-F]{4}).*PID_([0-9A-F]{4})");

    public IdentidadTabletaJPen {
        if (identificadorPublico == null || identificadorPublico.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador publico de la tableta no puede estar vacio");
        }
    }

    public static IdentidadTabletaJPen desdePen(
            String identificadorPublico,
            String identificadorFisico,
            String nombreVisible) {
        String datos = ((identificadorFisico == null ? "" : identificadorFisico)
                + " " + (nombreVisible == null ? "" : nombreVisible)
                + " " + (identificadorPublico == null ? "" : identificadorPublico));
        Matcher matcher = VID_PID_PATH.matcher(datos);
        String vid = null;
        String pid = null;
        if (matcher.find()) {
            vid = matcher.group(1).toUpperCase(Locale.ROOT);
            pid = matcher.group(2).toUpperCase(Locale.ROOT);
        } else {
            matcher = VID_PID.matcher(datos);
            if (matcher.find()) {
                vid = matcher.group(1).toUpperCase(Locale.ROOT);
                pid = matcher.group(2).toUpperCase(Locale.ROOT);
            }
        }
        String ruta = datos.contains("\\\\?\\HID") ? datos.trim() : null;
        return new IdentidadTabletaJPen(
                identificadorPublico,
                identificadorFisico,
                nombreVisible,
                vid,
                pid,
                ruta);
    }

    public boolean tieneModelo() {
        return vid != null && pid != null;
    }
}
