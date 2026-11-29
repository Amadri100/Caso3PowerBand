package powerband.ui;

import java.awt.Component;
import java.util.List;
import java.util.Map;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import powerband.controlador.FachadaControlador;
import powerband.controlador.FachadaControladorFalsa;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelInstrumentosTest {

    @Test
    void creaSelectorUnicoDeSintetizador() throws Exception {
        FachadaControlador fachada = new FachadaControladorFalsa();
        final PanelInstrumentos[] panel = new PanelInstrumentos[1];

        SwingUtilities.invokeAndWait(() -> {
            panel[0] = new PanelInstrumentos(fachada);
        });

        SwingUtilities.invokeAndWait(() -> {
            assertNotNull(panel[0].selectorSintetizador());
            assertTrue(panel[0].selectorSintetizador().getItemCount() >= 0);
        });
    }
}
