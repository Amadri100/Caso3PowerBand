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
import powerband.input.ResultadoEnumeracionRawInput;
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
    public ResultadoEnumeracionRawInput listarIdentidades() {
        try {
            IntByReference cantidad = new IntByReference(0);
            int resultadoInicial = api.GetRawInputDeviceList(
                    null, cantidad, new WinUser.RAWINPUTDEVICELIST().sizeof());
            // -1 es un error de Windows/JNA; cantidad cero es una lista válida vacía.
            if (resultadoInicial == -1) {
                registrarError("No se pudo consultar la lista Raw Input");
                return ResultadoEnumeracionRawInput.error();
            }
            if (cantidad.getValue() <= 0) {
                return ResultadoEnumeracionRawInput.validada(List.of());
            }

            WinUser.RAWINPUTDEVICELIST[] dispositivos =
                    (WinUser.RAWINPUTDEVICELIST[])
                            new WinUser.RAWINPUTDEVICELIST().toArray(
                                    cantidad.getValue());
            int resultado = api.GetRawInputDeviceList(
                    dispositivos,
                    cantidad,
                    dispositivos[0].sizeof());
            // Si la segunda llamada falla, no se publica una lista parcial.
            if (resultado == -1) {
                registrarError("No se pudo enumerar la lista Raw Input");
                return ResultadoEnumeracionRawInput.error();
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
            return ResultadoEnumeracionRawInput.validada(
                    identidades);
        } catch (RuntimeException | LinkageError fallo) {
            registrarError("No se pudo enumerar dispositivos Raw Input", fallo);
            return ResultadoEnumeracionRawInput.error();
        }
    }

    private static void registrarError(String mensaje) {
        LoggerPowerBand.getInstance().registrar(Log.error(
                mensaje, OrigenLog.INPUT, null));
    }

    private static void registrarError(String mensaje, Throwable causa) {
        LoggerPowerBand.getInstance().registrar(Log.error(
                mensaje, OrigenLog.INPUT, causa));
    }

    private IdentidadTabletaRawInput leerIdentidad(Pointer handle) {
        IntByReference tamanioNombre = new IntByReference(0);
        // Con datos=nulo, Windows/JNA actualiza tamanioNombre con la longitud necesaria.
        int primeraConsulta = api.GetRawInputDeviceInfoW(
                handle, RIDI_DEVICENAME, Pointer.NULL, tamanioNombre);
        if (primeraConsulta == -1 || tamanioNombre.getValue() <= 0) {
            return null;
        }

        try (Memory nombre = new Memory(tamanioNombre.getValue())) {
            int segundaConsulta = api.GetRawInputDeviceInfoW(
                    handle, RIDI_DEVICENAME, nombre, tamanioNombre);
            // -1 indica fallo; no se interpreta una cadena parcial o incompleta.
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
