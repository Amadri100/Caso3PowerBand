package powerband.ui;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import powerband.controlador.FachadaControladorFalsa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelEspacioTrabajoTest {

    @Test
    void muestraEstadoYControlaSilencioYDescubrimiento() throws Exception {
        FachadaControladorFalsa controlador =
                new FachadaControladorFalsa();
        controlador.asignarDispositivo("microfono", "audio-demo");
        controlador.asignarSintetizador(
                "microfono", powerband.sintetizadores.IdSintetizador.PIANO);
        controlador.conectar();
        SwingUtilities.invokeAndWait(() -> {
            PanelEspacioTrabajo panel =
                    new PanelEspacioTrabajo(controlador);

            assertTrue(panel.indicador("microfono").getText()
                    .contains("conectado"));
            assertNotNull(controlador.superficieTableta().getParent());
            assertSame(panel, controlador.superficieTableta()
                    .getParent().getParent().getParent());
            panel.controlSilencioMicrofono().doClick();
            panel.controlModoDescubrimiento().doClick();

            assertTrue(controlador.microfonoSilenciado());
            assertFalse(controlador.modoDescubrimientoTableta());
        });

        assertEquals("CONECTADA",
                controlador.estadosEntradas().get("microfono").name());
        controlador.desconectar();
    }
}
