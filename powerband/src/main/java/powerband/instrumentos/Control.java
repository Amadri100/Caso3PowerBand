package powerband.instrumentos;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.util.Constantes;
import powerband.util.ConstantesNotas;
import powerband.util.Configuraciones;

public class Control extends Instrumento {

    private final Map<String, Integer> botonesActivos =
            new LinkedHashMap<>();
    private final Map<String, Integer> joysticksActivos =
            new LinkedHashMap<>();
    private final Map<String, Integer> regionesJoystick =
            new LinkedHashMap<>();
    private final Map<String, Long> ultimaPulsacionSuperior =
            new ConcurrentHashMap<>();
    private double presionGatilloIzquierdo;
    private double presionGatilloDerecho;

    public Control() {
        super(Constantes.NOMBRE_CONTROL);
    }

    public Control(Sintetizador sintetizador) {
        super(Constantes.NOMBRE_CONTROL, sintetizador);
    }

    public Control(Sintetizador sintetizador, BusComandos busComandos) {
        super(Constantes.NOMBRE_CONTROL, sintetizador, busComandos);
    }

    public Comando procesarEvento(EventoControl evento) {
        if (evento == null) {
            throw new IllegalArgumentException(
                    "El evento del control no puede ser nulo");
        }
        if (evento.tipo() == TipoComponenteControl.DESCONOCIDO) {
            registrarError(
                    "Componente de control desconocido",
                    new IllegalArgumentException(
                            "Componente desconocido: " + evento.componenteId()));
            return null;
        }
        if (evento.tipo() == TipoComponenteControl.BOTON) {
            if (esBotonSuperior(evento.componenteId())
                    || esPresionStick(evento.componenteId())) {
                return procesarBotonSuperior(evento);
            }
            if (esFlecha(evento.componenteId())) {
                return procesarFlecha(evento);
            }
            return procesarBoton(evento);
        }
        if (evento.tipo() == TipoComponenteControl.EJE) {
            return procesarJoystick(evento);
        }
        if (evento.tipo() == TipoComponenteControl.GATILLO) {
            return procesarGatillo(evento);
        }
        if (evento.tipo() == TipoComponenteControl.SOMBRERO) {
            return procesarSombrero(evento);
        }
        return null;
    }

    private Comando procesarJoystick(EventoControl evento) {
        String voiceId = evento.componenteId();
        double valor = evento.valor();
        double absoluto = Math.abs(valor);

        if (absoluto < Constantes.ZONA_MUERTA_JOYSTICK) {
            if (joysticksActivos.remove(voiceId) != null) {
                finalizarNota(voiceId);
            }
            regionesJoystick.remove(voiceId);
            return null;
        }

        int nota = notaRegion(valor);
        Integer notaActiva = joysticksActivos.get(voiceId);
        Integer regionActiva = regionesJoystick.get(voiceId);
        int region = region(valor);

        if (notaActiva == null) {
            ParametrosNota parametros = new ParametrosNota(
                    nota,
                    null,
                    amplitudActual());
            if (iniciarNota(voiceId, parametros)) {
                joysticksActivos.put(voiceId, nota);
                regionesJoystick.put(voiceId, region);
            }
            return null;
        }

        if (regionActiva != null
                && Math.abs(region - regionActiva)
                        <= 0) {
            return null;
        }
        if (regionActiva != null
                && Math.abs(valor - regionCentro(regionActiva))
                        < Constantes.HISTERESIS_JOYSTICK) {
            return null;
        }
        actualizarNota(voiceId,
                new ParametrosNota(nota, null, amplitudActual()));
        joysticksActivos.put(voiceId, nota);
        regionesJoystick.put(voiceId, region);
        return null;
    }

    private Comando procesarGatillo(EventoControl evento) {
        double presion = (evento.valor() + 1.0) / 2.0;
        presion = Math.max(Constantes.PRESION_MINIMA,
                Math.min(Constantes.PRESION_MAXIMA, presion));
        String nombre = evento.componenteId().toLowerCase(java.util.Locale.ROOT);
        boolean derecho = nombre.contains("right")
                || nombre.contains("derecho")
                || nombre.contains("gatillo-derecho")
                || nombre.contains("gatillo_derecho")
                || nombre.endsWith("rz")
                || nombre.equals("rz");
        boolean izquierdo = nombre.contains("left")
                || nombre.contains("izquierdo")
                || nombre.contains("gatillo-izquierdo")
                || nombre.contains("gatillo_izquierdo")
                || nombre.contains("brake")
                || nombre.endsWith(":lz")
                || nombre.equals("lz")
                || nombre.endsWith(":z")
                || nombre.equals("z");
        if (derecho) {
            presionGatilloDerecho = presion;
        } else if (izquierdo) {
            presionGatilloIzquierdo = presion;
        }
        actualizarAmplitudTodasLasNotas();
        return null;
    }

    public void actualizarAmplitudTodasLasNotas() {
        if (!comprobarSintetizador()) {
            return;
        }
        double amplitud = amplitudActual();
        java.util.LinkedHashSet<String> voces =
                new java.util.LinkedHashSet<>();
        voces.addAll(botonesActivos.keySet());
        voces.addAll(joysticksActivos.keySet());
        for (String voiceId : voces) {
            Integer nota = botonesActivos.containsKey(voiceId)
                    ? botonesActivos.get(voiceId)
                    : joysticksActivos.containsKey(voiceId)
                    ? joysticksActivos.get(voiceId)
                    : null;
            if (nota == null) {
                continue;
            }
            actualizarNota(voiceId,
                    new ParametrosNota(nota, null, amplitud));
        }
    }

    private int region(double valor) {
        double normalizado = (valor + 1.0) / 2.0;
        int region = (int) Math.floor(
                normalizado * Constantes.CANTIDAD_REGIONES_JOYSTICK);
        return Math.max(0,
                Math.min(Constantes.CANTIDAD_REGIONES_JOYSTICK - 1,
                        region));
    }

    private double regionCentro(int region) {
        double normalizado =
                (region + 0.5)
                        / Constantes.CANTIDAD_REGIONES_JOYSTICK;
        return normalizado * 2.0 - 1.0;
    }

    private int notaRegion(double valor) {
        int region = region(valor);
        int nota = region * Constantes.NOTAS_POR_REGION_JOYSTICK;
        return Math.max(Constantes.NOTA_MIDI_MINIMA,
                Math.min(Constantes.NOTA_MIDI_MAXIMA, nota));
    }

    private Comando procesarBoton(EventoControl evento) {
        String voiceId = evento.componenteId();
        if (evento.presionado()) {
            Integer notaActiva = botonesActivos.get(voiceId);
            if (notaActiva != null) {
                actualizarNota(voiceId,
                        new ParametrosNota(
                                notaActiva, null, amplitudActual()));
                return null;
            }
            int nota = notaBoton(voiceId);
            ParametrosNota parametros = new ParametrosNota(
                    nota,
                    null,
                    amplitudActual());
            if (!iniciarNota(voiceId, parametros)) {
                return null;
            }
            botonesActivos.put(voiceId, nota);
            return null;
        }
        Integer nota = botonesActivos.remove(voiceId);
        if (nota == null) {
            return null;
        }
        finalizarNota(voiceId);
        return null;
    }

    private boolean esBotonSuperior(String componenteId) {
        String nombre = componenteId.toLowerCase(java.util.Locale.ROOT);
        return nombre.contains("l1")
                || nombre.contains("r1")
                || nombre.contains("l2")
                || nombre.contains("r2")
                || nombre.contains("lb")
                || nombre.contains("rb");
    }

    private boolean esPresionStick(String componenteId) {
        String nombre = componenteId.toLowerCase(java.util.Locale.ROOT);
        return nombre.contains("thumb")
                || nombre.contains("stick")
                || nombre.contains("click");
    }

    private Comando procesarBotonSuperior(EventoControl evento) {
        if (!evento.presionado()) {
            return null;
        }
        long momento = System.nanoTime();
        Long anterior =
                ultimaPulsacionSuperior.get(evento.componenteId());
        if (pulsacionReciente(anterior, momento)) {
            return null;
        }
        ultimaPulsacionSuperior.put(evento.componenteId(), momento);
        int nota = notaBotonSuperior(evento.componenteId());
        ejecutarNotaPuntual(new ParametrosNota(
                nota,
                Constantes.DURACION_NOTA_SUPERIOR_CONTROL_MS,
                amplitudActual()));
        return null;
    }

    private boolean pulsacionReciente(Long anterior, long momento) {
        return anterior != null
                && momento - anterior
                        < TimeUnit.MILLISECONDS.toNanos(
                                Constantes.ANTIRREBOTE_CONTROL_MS);
    }

    private int notaBotonSuperior(String componenteId) {
        String nombre = componenteId.toLowerCase(java.util.Locale.ROOT);
        if (nombre.contains("l1") || nombre.contains("lb")) {
            return ConstantesNotas.DO3;
        }
        if (nombre.contains("r1") || nombre.contains("rb")) {
            return ConstantesNotas.MI3;
        }
        if (nombre.contains("l2")) {
            return 55;
        }
        if (nombre.contains("r2")) {
            return ConstantesNotas.LA3;
        }
        if (nombre.contains("left")) {
            return 50;
        }
        if (nombre.contains("right")) {
            return 54;
        }
        int desplazado =
                (componenteId.hashCode() & Integer.MAX_VALUE) % 128;
        return desplazado;
    }

    private boolean esFlecha(String componenteId) {
        String nombre = componenteId.toLowerCase(java.util.Locale.ROOT);
        return nombre.contains("up")
                || nombre.contains("arriba")
                || nombre.contains("down")
                || nombre.contains("abajo")
                || nombre.contains("left")
                || nombre.contains("izquierda")
                || nombre.contains("right")
                || nombre.contains("derecha")
                || nombre.contains("pov")
                || nombre.contains("dpad")
                || nombre.contains("hat");
    }

    private Comando procesarFlecha(EventoControl evento) {
        if (evento.presionado()) {
            activarFlecha(evento.componenteId());
        }
        return null;
    }

    private Comando procesarSombrero(EventoControl evento) {
        Integer direccion = direccionSombrero(evento.valor());
        if (direccion != null) {
            activarFlechaDireccion(direccion);
        }
        return null;
    }

    private Integer direccionSombrero(double valor) {
        if (valor < -0.85) {
            return null;
        }
        if (Math.abs(valor) < 0.12) {
            return Constantes.NOTA_FLECHA_ARRIBA;
        }
        if (valor > 0.12 && valor < 0.38) {
            return Constantes.NOTA_FLECHA_DERECHA;
        }
        if (valor >= 0.38 && valor < 0.62) {
            return Constantes.NOTA_FLECHA_ABAJO;
        }
        if (valor >= 0.62 && valor < 0.88) {
            return Constantes.NOTA_FLECHA_IZQUIERDA;
        }
        return null;
    }

    private void activarFlecha(String componenteId) {
        String nombre = componenteId.toLowerCase(java.util.Locale.ROOT);
        Integer nota;
        if (nombre.contains("arriba") || nombre.contains("up")) {
            nota = Constantes.NOTA_FLECHA_ARRIBA;
        } else if (nombre.contains("derecha") || nombre.contains("right")) {
            nota = Constantes.NOTA_FLECHA_DERECHA;
        } else if (nombre.contains("abajo") || nombre.contains("down")) {
            nota = Constantes.NOTA_FLECHA_ABAJO;
        } else if (nombre.contains("izquierda") || nombre.contains("left")) {
            nota = Constantes.NOTA_FLECHA_IZQUIERDA;
        } else {
            return;
        }
        activarFlechaDireccion(nota);
    }

    private void activarFlechaDireccion(int nota) {
        long momento = System.nanoTime();
        String clave = "flecha:" + nota;
        Long anterior = ultimaPulsacionSuperior.get(clave);
        if (pulsacionReciente(anterior, momento)) {
            return;
        }
        ultimaPulsacionSuperior.put(clave, momento);
        ejecutarNotaPuntual(new ParametrosNota(
                nota,
                Constantes.DURACION_NOTA_SUPERIOR_CONTROL_MS,
                amplitudActual()));
    }

    private int notaBoton(String componenteId) {
        int hash = componenteId.hashCode();
        int desplazado = (hash & Integer.MAX_VALUE) % 128;
        return desplazado;
    }

    public boolean botonesActivos(String voiceId) {
        return botonesActivos.containsKey(voiceId);
    }

    public boolean joystickActivo(String voiceId) {
        return joysticksActivos.containsKey(voiceId);
    }

    public double amplitudActual() {
        double nivelConfigurado = amplitudConfigurada();
        double amplitudBase = nivelConfigurado
                * (1.0 - Constantes.AMPLITUD_INCREMENTO_GATILLO_DERECHO);
        double amplitud = amplitudBase
                + presionGatilloDerecho
                        * Constantes.AMPLITUD_INCREMENTO_GATILLO_DERECHO
                        * nivelConfigurado
                - presionGatilloIzquierdo
                        * Constantes.AMPLITUD_DECREMENTO_GATILLO_IZQUIERDO
                        * nivelConfigurado;
        return Math.max(Constantes.AMPLITUD_MINIMA,
                Math.min(Constantes.AMPLITUD_MAXIMA, amplitud));
    }

    @Override
    public void restablecerAFabrica() {
        for (String voiceId : botonesActivos.keySet()) {
            finalizarNota(voiceId);
        }
        for (String voiceId : joysticksActivos.keySet()) {
            finalizarNota(voiceId);
        }
        botonesActivos.clear();
        joysticksActivos.clear();
        regionesJoystick.clear();
        presionGatilloIzquierdo = 0.0;
        presionGatilloDerecho = 0.0;
        ultimaPulsacionSuperior.clear();
        super.restablecerAFabrica();
    }

    private static void validarValorNormalizado(
            String nombre, double valor) {
        if (valor < Constantes.VALOR_MUSICAL_MINIMO
                || valor > Constantes.VALOR_MUSICAL_MAXIMO) {
            throw new IllegalArgumentException(
                    "El " + nombre + " del control debe estar entre 0 y 1");
        }
    }

    private static double amplitudConfigurada() {
        return ((Number) Configuraciones.getInstance().getOpcion(
                Constantes.OPCION_AMPLITUD_GENERAL)).doubleValue();
    }
}
