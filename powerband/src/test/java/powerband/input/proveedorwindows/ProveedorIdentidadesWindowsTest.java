package powerband.input.proveedorwindows;

import org.junit.jupiter.api.Test;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;

import powerband.input.EstadoEnumeracionRawInput;
import powerband.input.ResultadoEnumeracionRawInput;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ProveedorIdentidadesWindowsTest {

    @Test
    void extraeElNumeroSerieDeUnaRutaHid() {
        String ruta =
                "\\\\?\\HID#VID_056A&PID_0374&Col02"
                        + "#7&12345&0&0000#{4d1e55b2-f16f-11cf-88cb-001111000030}";

        assertEquals("7&12345&0&0000", 
                ProveedorIdentidadesWindows.extraerNumeroSerie(ruta));
    }

    @Test
    void unaRutaSinComponentesNoProduceSerial() {
        assertNull(ProveedorIdentidadesWindows.extraerNumeroSerie(
                "\\\\?\\HID#VID_056A&PID_0374"));
    }

    @Test
    void unaRutaSinIdentidadNoProduceSerial() {
        assertNull(ProveedorIdentidadesWindows.extraerNumeroSerie(null));
    }

    @Test
    void unErrorDeEnumeracionDevuelveResultadoSinLanzarExcepcion() {
        ProveedorIdentidadesWindows proveedor =
                new ProveedorIdentidadesWindows(new ApiConError());

        ResultadoEnumeracionRawInput resultado =
                proveedor.listarIdentidades();

        assertEquals(
                EstadoEnumeracionRawInput.ERROR_VERIFICACION,
                resultado.estado());
        assertEquals(0, resultado.identidades().size());
    }

    private static final class ApiConError
            implements ApiRawInputWindows {

        @Override
        public int GetRawInputDeviceList(
                WinUser.RAWINPUTDEVICELIST[] dispositivos,
                IntByReference cantidad,
                int tamanio) {
            return -1;
        }

        @Override
        public int GetRawInputDeviceInfoW(
                Pointer dispositivo,
                int comando,
                Pointer datos,
                IntByReference tamanio) {
            return -1;
        }
    }
}
