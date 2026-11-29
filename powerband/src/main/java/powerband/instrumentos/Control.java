package powerband.instrumentos;

import java.util.LinkedHashMap;
import java.util.Map;

import powerband.comandos.BusComandos;
import powerband.comandos.Comando;
import powerband.comandos.ComandoPuntual;
import powerband.sintetizadores.Sintetizador;
import powerband.sintetizadores.ParametrosNota;
import powerband.input.EventoControl;
import powerband.input.TipoComponenteControl;
import powerband.util.Constantes;

public class Control extends Instrumento {

    private final Map<String, Integer> botonesActivos =
            new LinkedHashMap<>();
    private final Map<String, Integer> joysticksActivos =
            new LinkedHashMap<>();
    private final Map<String, Integer> regionesJoystick =
            new LinkedHashMap<>();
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

    public Comando convertirEvento(double eje, double valor) {
        if (!Double.isFinite(eje) || !Double.isFinite(valor)) {
            throw new IllegalArgumentException(
                    "El evento del control debe contener valores finitos");
        }
        validarValorNormalizado("eje", eje);
        validarValorNormalizado("valor", valor);
        if (!comprobarSintetizador()) {
            return null;
        }
        int nota = (int) Math.round(
                eje * Constantes.NOTA_MIDI_MAXIMA);
        int duracionMs = Math.max(
                Constantes.DURACION_MINIMA_MS,
                (int) Math.round(
                        valor * Constantes.DURACION_MAXIMA_CONTROL_MS));
        ParametrosNota parametros = new ParametrosNota(nota, duracionMs);
        Sintetizador destino = sintetizador();
        Comando comando = new ComandoPuntual(
                destino, parametros);
        enviarComando(comando);
        return comando;
    }

    public Comando procesarEvento(double eje, double valor) {
        return convertirEvento(eje, valor);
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
            return procesarBoton(evento);
        }
        if (evento.tipo() == TipoComponenteControl.EJE) {
            return procesarJoystick(evento);
        }
        if (evento.tipo() == TipoComponenteControl.GATILLO) {
            return procesarGatillo(evento);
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
                || nombre.endsWith("lz")
                || nombre.equals("lz");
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
                    : joysticksActivos.get(voiceId);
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
                        new ParametrosNota(notaActiva));
                return null;
            }
            int nota = notaBoton(voiceId);
            ParametrosNota parametros = new ParametrosNota(
                    nota,
                    null,
                    Constantes.AMPLITUD_GENERAL_DEFECTO);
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
        double amplitud = Constantes.AMPLITUD_GENERAL_DEFECTO
                + presionGatilloDerecho
                        * Constantes.AMPLITUD_INCREMENTO_GATILLO_DERECHO
                - presionGatilloIzquierdo
                        * Constantes.AMPLITUD_DECREMENTO_GATILLO_IZQUIERDO;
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
}
