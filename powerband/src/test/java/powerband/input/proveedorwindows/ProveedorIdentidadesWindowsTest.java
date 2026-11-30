package powerband.input.proveedorwindows;

import org.junit.jupiter.api.Test;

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
}
