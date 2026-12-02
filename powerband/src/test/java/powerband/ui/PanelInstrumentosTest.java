package powerband.ui;

import java.awt.Component;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import powerband.controlador.FachadaControlador;
import powerband.controlador.FachadaControladorFalsa;
import powerband.controlador.ObservadorEstado;
import powerband.controlador.ResultadoActualizacionDispositivos;
import powerband.util.DispositivoEntrada;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelInstrumentosTest {

    @Test
    void permiteConsultarTabletaDespuesDeUnFalloDeActualizacion() throws Exception {
        FachadaControladorFalsa base = new FachadaControladorFalsa();
        CountDownLatch inicial = new CountDownLatch(1);
        CountDownLatch refrescado = new CountDownLatch(1);
        CountDownLatch tableta = new CountDownLatch(1);
        FachadaControlador fachada = (FachadaControlador) Proxy.newProxyInstance(
                FachadaControlador.class.getClassLoader(),
                new Class<?>[] {FachadaControlador.class}, (proxy, metodo, argumentos) -> {
                    if ("actualizarDispositivos".equals(metodo.getName())) {
                        return new ResultadoActualizacionDispositivos(Map.of(
                                "microfono", List.of(new DispositivoEntrada("audio-nuevo", "Audio")),
                                "control", List.of()),
                                Map.of("tableta", new IllegalStateException("Superficie no visible")));
                    }
                    return metodo.invoke(base, argumentos);
                });
        PanelInstrumentos[] panel = new PanelInstrumentos[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = new PanelInstrumentos(fachada, fallo -> { });
            panel[0].selectorDispositivo().addActionListener(evento -> {
                if (panel[0].selectorDispositivo().getItemCount() > 0) {
                    String id = panel[0].selectorDispositivo().getItemAt(0).id();
                    if ("audio-demo".equals(id)) {
                        inicial.countDown();
                    } else if ("audio-nuevo".equals(id)) {
                        refrescado.countDown();
                    } else if ("lapiz-demo".equals(id)) {
                        tableta.countDown();
                    }
                }
            });
        });
        assertTrue(inicial.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> panel[0].botonActualizar().doClick());
        assertTrue(refrescado.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() ->
                panel[0].listaInstrumentos().setSelectedValue("tableta", true));
        assertTrue(tableta.await(5, TimeUnit.SECONDS));
    }

    @Test
    void invalidaCatalogoSiHayDesconexionDuranteActualizacion() throws Exception {
        FachadaControladorFalsa base = new FachadaControladorFalsa();
        AtomicReference<ObservadorEstado> observador = new AtomicReference<>();
        CountDownLatch inicio = new CountDownLatch(1);
        CountDownLatch continuar = new CountDownLatch(1);
        CountDownLatch inicial = new CountDownLatch(1);
        CountDownLatch actualizado = new CountDownLatch(1);
        AtomicInteger consultas = new AtomicInteger();
        FachadaControlador fachada = (FachadaControlador) Proxy.newProxyInstance(
                FachadaControlador.class.getClassLoader(),
                new Class<?>[] {FachadaControlador.class}, (proxy, metodo, argumentos) -> {
                    if ("registrarObservadorEstado".equals(metodo.getName())) {
                        observador.set((ObservadorEstado) argumentos[0]);
                        return null;
                    }
                    if ("listarDispositivos".equals(metodo.getName())
                            && argumentos != null && argumentos.length == 1
                            && "microfono".equals(argumentos[0])) {
                        return consultas.getAndIncrement() == 0
                                ? List.of(new DispositivoEntrada("audio-demo", "Anterior"))
                                : List.of(new DispositivoEntrada("audio-nuevo", "Nuevo"));
                    }
                    if ("actualizarDispositivos".equals(metodo.getName())) {
                        inicio.countDown();
                        if (!continuar.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("No se liberó la actualización");
                        }
                        return new ResultadoActualizacionDispositivos(Map.of(
                                "microfono", List.of(new DispositivoEntrada("audio-demo", "Anterior")),
                                "control", List.of(), "tableta", List.of()), Map.of());
                    }
                    return metodo.invoke(base, argumentos);
                });
        PanelInstrumentos[] panel = new PanelInstrumentos[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = new PanelInstrumentos(fachada, fallo -> {
                throw new AssertionError(fallo);
            });
            panel[0].addNotify();
            panel[0].selectorDispositivo().addActionListener(evento -> {
                if (panel[0].selectorDispositivo().getItemCount() > 0) {
                    String id = panel[0].selectorDispositivo().getItemAt(0).id();
                    if ("audio-demo".equals(id)) {
                        inicial.countDown();
                    } else if ("audio-nuevo".equals(id)) {
                        actualizado.countDown();
                    }
                }
            });
        });
        try {
            assertTrue(inicial.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> panel[0].botonActualizar().doClick());
            assertTrue(inicio.await(5, TimeUnit.SECONDS));
            observador.get().dispositivoDesconectado("microfono");
            SwingUtilities.invokeAndWait(() -> { });
            continuar.countDown();
            assertTrue(actualizado.await(5, TimeUnit.SECONDS));
            assertTrue(consultas.get() >= 2);
        } finally {
            continuar.countDown();
            SwingUtilities.invokeAndWait(panel[0]::removeNotify);
        }
    }

    @Test
    void actualizarUnaVezMuestraCatalogosDeTodosLosInstrumentos() throws Exception {
        FachadaControladorFalsa base = new FachadaControladorFalsa();
        AtomicInteger consultas = new AtomicInteger();
        AtomicInteger actualizaciones = new AtomicInteger();
        FachadaControlador fachada = (FachadaControlador) Proxy.newProxyInstance(
                FachadaControlador.class.getClassLoader(),
                new Class<?>[] {FachadaControlador.class}, (proxy, metodo, argumentos) -> {
                    if ("listarDispositivos".equals(metodo.getName())
                            && argumentos != null && argumentos.length == 1) {
                        consultas.incrementAndGet();
                    }
                    if ("actualizarDispositivos".equals(metodo.getName())) {
                        actualizaciones.incrementAndGet();
                        return new ResultadoActualizacionDispositivos(Map.of(
                                "microfono", List.of(new DispositivoEntrada("audio-nuevo", "Audio")),
                                "control", List.of(new DispositivoEntrada("mando-nuevo", "Mando")),
                                "tableta", List.of(new DispositivoEntrada("lapiz-nuevo", "Lápiz"))),
                                Map.of());
                    }
                    return metodo.invoke(base, argumentos);
                });
        CountDownLatch inicial = new CountDownLatch(1);
        CountDownLatch mando = new CountDownLatch(1);
        CountDownLatch audio = new CountDownLatch(1);
        PanelInstrumentos[] panel = new PanelInstrumentos[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = new PanelInstrumentos(fachada, fallo -> {
                throw new AssertionError(fallo);
            });
            panel[0].selectorDispositivo().addActionListener(evento -> {
                if (panel[0].selectorDispositivo().getItemCount() == 0) {
                    return;
                }
                String id = panel[0].selectorDispositivo().getItemAt(0).id();
                if ("audio-demo".equals(id)) {
                    inicial.countDown();
                } else if ("mando-nuevo".equals(id)) {
                    mando.countDown();
                } else if ("audio-nuevo".equals(id)) {
                    audio.countDown();
                }
            });
        });
        assertTrue(inicial.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> panel[0].botonActualizar().doClick());
        assertTrue(audio.await(5, TimeUnit.SECONDS));
        int consultasAntes = consultas.get();
        SwingUtilities.invokeAndWait(() ->
                panel[0].listaInstrumentos().setSelectedValue("control", true));
        assertTrue(mando.await(5, TimeUnit.SECONDS));
        assertEquals(1, actualizaciones.get());
        assertEquals(consultasAntes, consultas.get());
    }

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
