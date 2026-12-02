package powerband.ui;

import javax.swing.SwingUtilities;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import powerband.controlador.FachadaControladorFalsa;
import powerband.controlador.FachadaControlador;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelEspacioTrabajoTest {

    @Test
    void reflejaGrabacionInicialFinalizacionYDesconexion() throws Exception {
        FachadaControladorFalsa controlador = new FachadaControladorFalsa();
        controlador.conectar();
        controlador.iniciarGrabacion();
        FachadaControlador fachada = (FachadaControlador) Proxy.newProxyInstance(
                FachadaControlador.class.getClassLoader(),
                new Class<?>[] {FachadaControlador.class},
                (proxy, metodo, argumentos) -> metodo.getName().equals("superficieTableta")
                        ? null : metodo.invoke(controlador, argumentos));
        AtomicReference<PanelEspacioTrabajo> referencia = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            PanelEspacioTrabajo panel = new PanelEspacioTrabajo(fachada);
            referencia.set(panel);
            panel.addNotify();
            assertEquals("Grabación: Grabando", panel.estadoGrabacion().getText());
        });
        controlador.detenerGrabacion("Nueva");
        SwingUtilities.invokeAndWait(() -> assertEquals("Grabación: Inactivo",
                referencia.get().estadoGrabacion().getText()));
        controlador.iniciarGrabacion();
        SwingUtilities.invokeAndWait(() -> assertEquals("Grabación: Grabando",
                referencia.get().estadoGrabacion().getText()));
        controlador.desconectar();
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Grabación: Inactivo", referencia.get().estadoGrabacion().getText());
            referencia.get().removeNotify();
        });
    }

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
