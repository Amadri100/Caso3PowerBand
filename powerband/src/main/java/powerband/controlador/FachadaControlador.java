package powerband.controlador;

import java.awt.Component;
import java.util.List;
import java.util.Map;

import powerband.input.EstadoEntrada;
import powerband.sintetizadores.IdSintetizador;
import powerband.util.DispositivoEntrada;

public interface FachadaControlador {

    public boolean conectar();

    public void desconectar();

    public List<String> listarDispositivos();

    public List<DispositivoEntrada> listarDispositivos(String instrumentoId);

    public ResultadoActualizacionDispositivos actualizarDispositivos();

    public Component superficieTableta();

    public void establecerModoDescubrimientoTableta(boolean activo);

    public boolean modoDescubrimientoTableta();

    public Map<String, EstadoEntrada> estadosEntradas();

    public void establecerMicrofonoSilenciado(boolean silenciado);

    public boolean microfonoSilenciado();

    public boolean asignarDispositivo(String instrumentoId, String dispositivoId);

    public boolean asignarSintetizador(
            String instrumentoId,
            IdSintetizador sintetizadorId);

    public List<String> listarInstrumentos();

    public List<IdSintetizador> listarSintetizadores();

    public Map<String, String> dispositivoPorInstrumento();

    public Map<String, IdSintetizador> sintetizadorPorInstrumento();

    public Map<String, Object> opcionesConfigurables();

    public Object consultarOpcion(String clave);

    public void establecerOpcion(String clave, Object valor);

    public void iniciarGrabacion();

    public void detenerGrabacion(String nombre);

    public List<String> listarSesiones();

    public List<String> buscarSesiones(String nombre);

    public List<DetalleSesion> listarDetallesSesiones();

    public List<DetalleSesion> buscarDetallesSesiones(String nombre);

    public boolean reproducirSesion(String nombre);

    public boolean detenerReproduccion();

    public EstadoControlador estadoActual();

    public void registrarObservadorEstado(ObservadorEstado observador);

    public void retirarObservadorEstado(ObservadorEstado observador);
}
