package powerband.input;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Component;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import jpen.PLevel;
import jpen.PLevelEvent;
import jpen.PenDevice;
import jpen.PenManager;
import jpen.PenProvider;
import jpen.event.PenAdapter;
import jpen.event.PenManagerListener;
import jpen.provider.wintab.WintabProvider;

import powerband.instrumentos.Tableta;
import powerband.util.Constantes;
import powerband.util.DispositivoEntrada;

public class EntradaTableta extends Entrada {

    private final Tableta tableta;
    private final Canvas superficie = new Canvas();
    private final Map<Byte, PenDevice> dispositivosDetectados = new ConcurrentHashMap<>();
    private volatile PenManager manager;
    private volatile String dispositivoSeleccionado;
    private volatile boolean modoDescubrimiento = true;
    private volatile Consumer<String> observadorRetiro;
    private final ConfirmadorPresenciaTableta confirmadorPresencia;

    public EntradaTableta() {
        this((Tableta) null, null);
    }

    public EntradaTableta(Tableta tableta) {
        this(tableta, null);
    }

    public EntradaTableta(Tableta tableta,
                          Consumer<Entrada> callbackDesconexion) {
        this(tableta, callbackDesconexion,
                FabricaConfirmadorPresenciaTableta.crear());
    }

    EntradaTableta(Tableta tableta,
                   Consumer<Entrada> callbackDesconexion,
                   ConfirmadorPresenciaTableta confirmadorPresencia) {
        super("tableta", callbackDesconexion);
        this.tableta = tableta;
        this.confirmadorPresencia = Objects.requireNonNull(
                confirmadorPresencia, "confirmadorPresencia");
        superficie.setBackground(Color.WHITE);
    }

    public Component superficie() {
        return superficie;
    }

    public synchronized List<DispositivoEntrada> dispositivosCompatibles() {
        if (!superficie.isShowing()) {
            throw new IllegalStateException("La superficie de la tableta no esta visible");
        }
        if (manager == null) {
            try {
                PenManager nuevo = new PenManager(superficie);
                nuevo.pen.addListener(new ListenerTableta());
                nuevo.addListener(new PenManagerListener() {
                    @Override
                    public void penDeviceAdded(PenProvider.Constructor constructor, PenDevice dispositivo) {
                        registrarDispositivo(dispositivo);
                    }

                    @Override
                    public void penDeviceRemoved(PenProvider.Constructor constructor, PenDevice dispositivo) {
                        if (dispositivosDetectados.remove(dispositivo.getId(), dispositivo)) {
                            confirmarRetiro(dispositivo);
                        }
                    }
                });
                manager = nuevo;
            } catch (LinkageError fallo) {
                throw new IllegalStateException("No se pudo cargar JPen para la tableta", fallo);
            }
        }
        if (manager.getProvider(WintabProvider.class) == null) {
            throw new IllegalStateException(
                    "No se pudo iniciar Wintab; compruebe el controlador de la tableta");
        }
        List<PenDevice> dispositivos = dispositivosDetectados.values().stream()
                .filter(dispositivo -> dispositivo.getProvider() instanceof WintabProvider)
                .filter(PenDevice::getEnabled)
                .filter(dispositivo -> dispositivo.getPhysicalId() != null
                        && !dispositivo.getPhysicalId().isBlank())
                .toList();
        Map<String, Long> cantidades = dispositivos.stream()
                .collect(Collectors.groupingBy(EntradaTableta::identificador,
                        Collectors.counting()));
        return dispositivos.stream()
                .filter(dispositivo -> cantidades.get(identificador(dispositivo)) == 1)
                .map(dispositivo -> new DispositivoEntrada(identificador(dispositivo),
                        dispositivo.getName() + " (" + dispositivo.getPhysicalId() + ")"))
                .toList();
    }

    @Override
    public List<DispositivoEntrada> listarSeleccionables() {
        return dispositivosCompatibles();
    }

    @Override
    public boolean seleccionarDispositivo(String id) {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("El identificador de la tableta no puede estar vacio");
        }
        dispositivoSeleccionado = id;
        return true;
    }

    @Override
    public String dispositivoSeleccionado() {
        return dispositivoSeleccionado;
    }

    @Override
    public void limpiarDispositivoSeleccionado() {
        dispositivoSeleccionado = null;
    }

    @Override
    public boolean estaDisponible(String id) {
        return dispositivosCompatibles().stream()
                .anyMatch(dispositivo -> dispositivo.id().equals(id));
    }

    public void establecerModoDescubrimiento(boolean activo) {
        modoDescubrimiento = activo;
    }

    public void registrarObservadorRetiro(Consumer<String> observador) {
        observadorRetiro = Objects.requireNonNull(observador, "observador");
    }
 
    public ResultadoVerificacionTableta verificarPresenciaTableta(
            String id) {
        Objects.requireNonNull(id, "id");
        PenDevice dispositivo = dispositivosDetectados.values().stream()
                .filter(actual -> identificador(actual).equals(id))
                .findFirst()
                .orElse(null);
        String fisico = dispositivo == null
                ? id.startsWith("tableta:")
                        ? id.substring("tableta:".length())
                        : id
                : dispositivo.getPhysicalId();
        String nombre = dispositivo == null ? "" : dispositivo.getName();
        IdentidadTabletaJPen identidad =
                IdentidadTabletaJPen.desdePen(
                        id, fisico, nombre);
        return confirmadorPresencia.verificar(identidad);
    }

    private void confirmarRetiro(PenDevice dispositivo) {
        String id = identificador(dispositivo);
        if (!id.equals(dispositivoSeleccionado)) {
            return;
        }
        ResultadoVerificacionTableta resultado =
                verificarPresenciaDispositivo(dispositivo, id);
        if (resultado != ResultadoVerificacionTableta.NO_ENCONTRADA_CONFIRMADA) {
            return;
        }
        // Indica el retiro al observador
        Consumer<String> observador = observadorRetiro;
        if (observador != null) {
            observador.accept(id);
        }
    }

    private ResultadoVerificacionTableta verificarPresenciaDispositivo(
            PenDevice dispositivo,
            String id) {
        IdentidadTabletaJPen identidad =
                IdentidadTabletaJPen.desdePen(
                        id,
                        dispositivo.getPhysicalId(),
                        dispositivo.getName());
        return confirmadorPresencia.verificar(identidad);
    }

    private static String identificador(PenDevice dispositivo) {
        return "tableta:" + dispositivo.getPhysicalId();
    }

    private void registrarDispositivo(PenDevice dispositivo) {
        if (dispositivo == null
                || !(dispositivo.getProvider() instanceof WintabProvider)
                || !dispositivo.getEnabled()
                || dispositivo.getPhysicalId() == null
                || dispositivo.getPhysicalId().isBlank()) {
            return;
        }
        dispositivosDetectados.put(dispositivo.getId(), dispositivo);
    }

    public double[] normalizarPosicion(double posicionX,
                                       double posicionY,
                                       double presion) {
        Rectangle area = areaCompletaPantallas();
        validarValor("posicionX", posicionX, area.getMinX(), area.getMaxX());
        validarValor("posicionY", posicionY, area.getMinY(), area.getMaxY());
        validarValor("presion", presion, Constantes.PRESION_MINIMA,
                Constantes.PRESION_MAXIMA);
        MuestraTableta muestra = new MuestraTableta(
                NormalizadorEntrada.normalizar(
                        posicionX, area.getMinX(), area.getMaxX(),
                        Constantes.VALOR_MUSICAL_MINIMO,
                        Constantes.VALOR_MUSICAL_MAXIMO),
                NormalizadorEntrada.normalizar(
                        posicionY, area.getMinY(), area.getMaxY(),
                        Constantes.VALOR_MUSICAL_MINIMO,
                        Constantes.VALOR_MUSICAL_MAXIMO),
                presion);
        return new double[] {
                muestra.posicionX(),
                muestra.posicionY(),
                muestra.presion()
        };
    }

    public void procesarPosicion(double posicionX, double posicionY, double presion) {
        double[] normalizados = normalizarPosicion(posicionX, posicionY, presion);
        if (tableta != null) {
            tableta.convertirPosicion(normalizados[0], normalizados[1], normalizados[2]);
        }
    }

    public static Rectangle areaCompletaPantallas() {
        Rectangle area = new Rectangle();
        for (GraphicsDevice dispositivo
                : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            area = area.union(dispositivo.getDefaultConfiguration().getBounds());
        }
        return area;
    }

    @Override
    protected void ejecutarCaptura() throws InterruptedException {
        while (estaActiva()) {
            Thread.sleep(10);
        }
    }

    void procesarMuestra(String id, float x, float y, float presion, int ancho, int alto) {
        if (!estaActiva() || modoDescubrimiento || id == null
                || !id.equals(dispositivoSeleccionado)
                || ancho <= 0 || alto <= 0 || x < 0 || y < 0 || x > ancho || y > alto) {
            return;
        }
        MuestraTableta muestra = MuestraTableta.desdeSuperficie(
                x, y, presion, ancho, alto);
        if (tableta != null) {
            tableta.convertirPosicion(
                    muestra.posicionX(),
                    muestra.posicionY(),
                    muestra.presion());
        }
    }

    private final class ListenerTableta extends PenAdapter {
        @Override
        public void penLevelEvent(PLevelEvent evento) {
            PenDevice dispositivo = evento.getDevice();
            if (dispositivo == null || !(dispositivo.getProvider() instanceof WintabProvider)) {
                return;
            }
            registrarDispositivo(dispositivo);
            String id = identificador(dispositivo);
            long coincidencias = dispositivosDetectados.values().stream()
                    .filter(actual -> identificador(actual).equals(id)).count();
            if (coincidencias != 1) {
                return;
            }
            float x = evento.pen.getLevelValue(PLevel.Type.X);
            float y = evento.pen.getLevelValue(PLevel.Type.Y);
            float presion = evento.pen.getLevelValue(PLevel.Type.PRESSURE);
            int ancho = superficie.getWidth();
            int alto = superficie.getHeight();
            if (!superficie.isShowing()) {
                return;
            }
            try {
                procesarMuestra(id, x, y, presion, ancho, alto);
            } catch (RuntimeException excepcion) {
                if (estaActiva()) {
                    desconectar(excepcion.getMessage(), excepcion);
                }
            }
        }
    }
}
