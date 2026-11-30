package powerband.input.proveedorwindows;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;

import powerband.input.IdentidadTabletaRawInput;
import powerband.input.ProveedorIdentidadesRawInput;
import powerband.logging.Log;
import powerband.logging.LoggerPowerBand;
import powerband.logging.OrigenLog;

public final class ProveedorIdentidadesWindows
        implements ProveedorIdentidadesRawInput {

    private static final int RIDI_DEVICENAME = 0x20000007;
    private static final int RIM_TYPE_HID = 2;
    private static final Pattern VID_PID =
            Pattern.compile("(?i)VID_([0-9A-F]{4}).*PID_([0-9A-F]{4})");

    private final ApiRawInputWindows api;

    public ProveedorIdentidadesWindows() {
        this(Native.load("user32", ApiRawInputWindows.class));
    }

    ProveedorIdentidadesWindows(ApiRawInputWindows api) {
        this.api = api;
    }

    @Override
    public List<IdentidadTabletaRawInput> listarIdentidades() {
        try {
            IntByReference cantidad = new IntByReference(0);
            int resultadoInicial = api.GetRawInputDeviceList(
                    null, cantidad, new WinUser.RAWINPUTDEVICELIST().sizeof());
            if (resultadoInicial == -1 || cantidad.getValue() <= 0) {
                return List.of();
            }

            WinUser.RAWINPUTDEVICELIST[] dispositivos =
                    (WinUser.RAWINPUTDEVICELIST[])
                            new WinUser.RAWINPUTDEVICELIST().toArray(
                                    cantidad.getValue());
            int resultado = api.GetRawInputDeviceList(
                    dispositivos,
                    cantidad,
                    dispositivos[0].sizeof());
            if (resultado == -1) {
                throw new IllegalStateException(
                        "No se pudo enumerar la lista Raw Input");
            }

            List<IdentidadTabletaRawInput> identidades = new ArrayList<>();
            for (WinUser.RAWINPUTDEVICELIST dispositivo : dispositivos) {
                dispositivo.read();
                if (dispositivo.dwType != RIM_TYPE_HID) {
                    continue;
                }
                IdentidadTabletaRawInput identidad =
                        leerIdentidad(dispositivo.hDevice.getPointer());
                if (identidad != null) {
                    identidades.add(identidad);
                }
            }
            return List.copyOf(identidades);
        } catch (RuntimeException | LinkageError fallo) {
            LoggerPowerBand.getInstance().registrar(Log.error(
                    "No se pudo enumerar dispositivos Raw Input",
                    OrigenLog.INPUT, fallo));
            throw new IllegalStateException(
                    "No se pudo enumerar dispositivos Raw Input", fallo);
        }
    }

    private IdentidadTabletaRawInput leerIdentidad(Pointer handle) {
        IntByReference tamanioNombre = new IntByReference(0);
        int primeraConsulta = api.GetRawInputDeviceInfoW(
                handle, RIDI_DEVICENAME, Pointer.NULL, tamanioNombre);
        if (primeraConsulta == -1 || tamanioNombre.getValue() <= 0) {
            return null;
        }

        try (Memory nombre = new Memory(tamanioNombre.getValue())) {
            int segundaConsulta = api.GetRawInputDeviceInfoW(
                    handle, RIDI_DEVICENAME, nombre, tamanioNombre);
            if (segundaConsulta == -1) {
                return null;
            }
            String ruta = nombre.getWideString(0);
            Matcher coincidencia = VID_PID.matcher(ruta);
            boolean contieneVidPid = coincidencia.find();

            String vid = contieneVidPid
                    ? coincidencia.group(1).toUpperCase(Locale.ROOT)
                    : null;
            String pid = contieneVidPid
                    ? coincidencia.group(2).toUpperCase(Locale.ROOT)
                    : null;
            String rutaNormalizada = ruta.toLowerCase(Locale.ROOT);
            boolean esLapiz = rutaNormalizada.contains("digitizer")
                    || rutaNormalizada.contains("pen")
                    || rutaNormalizada.contains("tablet")
                    || rutaNormalizada.contains("wacom");

            return new IdentidadTabletaRawInput(
                    ruta,
                    extraerNumeroSerie(ruta),
                    vid,
                    pid,
                    "",
                    esLapiz);
        }
    }

    static String extraerNumeroSerie(String ruta) {
        if (ruta == null) {
            return null;
        }
        String[] partes = ruta.split("#");
        if (partes.length < 3) {
            return null;
        }
        String posible = partes[2];
        int finLlave = posible.indexOf('{');
        if (finLlave >= 0) {
            posible = posible.substring(0, finLlave);
        }
        posible = posible.trim();
        return posible.isBlank() ? null : posible;
    }
}
