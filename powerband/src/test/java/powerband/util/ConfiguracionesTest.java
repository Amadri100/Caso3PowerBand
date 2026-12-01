package powerband.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfiguracionesTest {

    @Test
    void usaValoresPorDefecto() {
        Configuraciones configuraciones = new Configuraciones();

        assertEquals(Constantes.HOST_DEFECTO, configuraciones.getHost());
        assertEquals(Constantes.PUERTO_DEFECTO, configuraciones.getPuerto());
        assertEquals(Boolean.FALSE, configuraciones.getOpcion(Constantes.OPCION_DEBUG_LOG));
        assertEquals(Constantes.UMBRAL_MICROFONO_DEFECTO,
                configuraciones.getOpcion(Constantes.OPCION_UMBRAL_MICROFONO));
    }

    @Test
    void permiteCambiarHostPuertoYOpciones() {
        Configuraciones configuraciones = new Configuraciones();

        configuraciones.setHost("localhost");
        configuraciones.setPuerto(9000);
        configuraciones.setOpcion("modo", "pruebas");

        assertEquals("localhost", configuraciones.getHost());
        assertEquals(9000, configuraciones.getPuerto());
        assertEquals("pruebas", configuraciones.getOpcion("modo"));
        assertTrue(configuraciones.getOpcionesModificables().containsKey("modo"));
    }

    @Test
    void rechazaPuertoFueraDeRango() {
        Configuraciones configuraciones = new Configuraciones();

        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setPuerto(0));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setPuerto(65536));
    }

    @Test
    void opcionDebugEsBooleanaYNoPuedeEliminarse() {
        Configuraciones configuraciones = new Configuraciones();
        configuraciones.setOpcion(Constantes.OPCION_DEBUG_LOG, true);
        assertEquals(Boolean.TRUE, configuraciones.getOpcion(Constantes.OPCION_DEBUG_LOG));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setOpcion(Constantes.OPCION_DEBUG_LOG, "true"));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.eliminarOpcion(Constantes.OPCION_DEBUG_LOG));
    }

    @Test
    void validaElUmbralConfigurableDelMicrofono() {
        Configuraciones configuraciones = new Configuraciones();

        configuraciones.setOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO, 0.0);
        assertEquals(0.0, configuraciones.getOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO));
        configuraciones.setOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO, 1.0);
        assertEquals(1.0, configuraciones.getOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO));

        configuraciones.setOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO, 0.15);

        assertEquals(0.15, configuraciones.getOpcion(
                Constantes.OPCION_UMBRAL_MICROFONO));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setOpcion(
                        Constantes.OPCION_UMBRAL_MICROFONO, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setOpcion(
                        Constantes.OPCION_UMBRAL_MICROFONO, -0.1));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setOpcion(
                        Constantes.OPCION_UMBRAL_MICROFONO, 1.1));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.setOpcion(
                        Constantes.OPCION_UMBRAL_MICROFONO, "0.5"));
        assertThrows(IllegalArgumentException.class,
                () -> configuraciones.eliminarOpcion(
                        Constantes.OPCION_UMBRAL_MICROFONO));
    }

    @Test
    void exponeUnaInstanciaCompartida() {
        assertSame(Configuraciones.getInstance(),
                Configuraciones.obtenerInstancia());
    }
}
