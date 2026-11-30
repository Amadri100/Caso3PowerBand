package powerband.input;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfirmadorPresenciaTabletaTest {

    @Test
    void elConfirmadorNoConfirmaRetiroAnteUnSoloResultadoNegativo() {
        AtomicInteger consultas = new AtomicInteger();
        ProveedorIdentidadesRawInput proveedor = () -> {
            consultas.incrementAndGet();
            return ResultadoEnumeracionRawInput.validada(List.of());
        };
        ConfirmadorPresenciaRawInputWindows confirmador =
                new ConfirmadorPresenciaRawInputWindows(
                        proveedor,
                        new CorrelacionadorTableta(),
                        milisegundos -> {});
        IdentidadTabletaJPen identidad = IdentidadTabletaJPen.desdePen(
                "tableta:lapiz",
                "lapiz",
                "Lapiz");

        ResultadoVerificacionTableta resultado =
                confirmador.verificar(identidad);

        assertEquals(
                ResultadoVerificacionTableta.NO_ENCONTRADA_CONFIRMADA,
                resultado);
        assertEquals(ConstantesConfirmacion.INTENTOS, consultas.get());
    }

    @Test
    void elConfirmadorDevuelveConectadaSiRawInputEncuentraLaIdentidad() {
        IdentidadTabletaJPen identidad =
                new IdentidadTabletaJPen(
                        "tableta:lapiz",
                        "SERIAL-1",
                        "Lapiz",
                        "056A",
                        "0374",
                        null);
        ProveedorIdentidadesRawInput proveedor =
                () -> ResultadoEnumeracionRawInput.validada(List.of(
                        new IdentidadTabletaRawInput(
                                "\\\\?\\HID#VID_056A&PID_0374&COL01"
                                        + "#SERIAL-1&1&0&0000",
                                "SERIAL-1",
                                "056A",
                                "0374",
                                "",
                                true)));

        ConfirmadorPresenciaRawInputWindows confirmador =
                new ConfirmadorPresenciaRawInputWindows(
                        proveedor,
                        new CorrelacionadorTableta(),
                        milisegundos -> {});

        assertEquals(
                ResultadoVerificacionTableta.CONECTADA,
                confirmador.verificar(identidad));
    }

    @Test
    void laImplementacionConservadoraNuncaConfirmaDesconexion() {
        ConfirmadorPresenciaTableta confirmador =
                new ConfirmadorPresenciaConservador();
        IdentidadTabletaJPen identidad = IdentidadTabletaJPen.desdePen(
                "tableta:lapiz",
                "lapiz",
                "Lapiz");

        assertEquals(
                ResultadoVerificacionTableta.ERROR_VERIFICACION,
                confirmador.verificar(identidad));
    }

    @Test
    void unResultadoDeEnumeracionConErrorProduceVerificacionConError() {
        ProveedorIdentidadesRawInput proveedor =
                () -> ResultadoEnumeracionRawInput.error();
        ConfirmadorPresenciaRawInputWindows confirmador =
                new ConfirmadorPresenciaRawInputWindows(
                        proveedor,
                        new CorrelacionadorTableta(),
                        milisegundos -> {});

        IdentidadTabletaJPen identidad = IdentidadTabletaJPen.desdePen(
                "tableta:lapiz",
                "lapiz",
                "Lapiz");

        assertEquals(
                ResultadoVerificacionTableta.ERROR_VERIFICACION,
                confirmador.verificar(identidad));
    }

    @Test
    void laFabricaUsaElFallbackFueraDeWindows() {
        String sistemaAnterior =
                System.getProperty("os.name");
        String activacionAnterior =
                System.getProperty("powerband.rawinput.enabled");
        try {
            System.setProperty("os.name", "Linux");
            System.setProperty("powerband.rawinput.enabled", "false");
            assertEquals(
                    ConfirmadorPresenciaConservador.class,
                    FabricaConfirmadorPresenciaTableta.crear().getClass());
        } finally {
            if (sistemaAnterior == null) {
                System.clearProperty("os.name");
            } else {
                System.setProperty("os.name", sistemaAnterior);
            }
            if (activacionAnterior == null) {
                System.clearProperty("powerband.rawinput.enabled");
            } else {
                System.setProperty(
                        "powerband.rawinput.enabled",
                        activacionAnterior);
            }
        }
    }

    private static final class ConstantesConfirmacion {
        private static final int INTENTOS = 3;
    }
}
