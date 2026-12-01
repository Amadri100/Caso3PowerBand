package powerband.util;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class AjusteAmplitudGatillos {

    private final CopyOnWriteArrayList<Runnable> observadores =
            new CopyOnWriteArrayList<>();
    private volatile double presionIzquierda;
    private volatile double presionDerecha;

    public void establecerPresion(boolean derecho, double presion) {
        if (!Double.isFinite(presion)
                || presion < Constantes.PRESION_MINIMA
                || presion > Constantes.PRESION_MAXIMA) {
            throw new IllegalArgumentException(
                    "La presión del gatillo debe estar entre 0 y 1");
        }
        if (derecho) {
            presionDerecha = presion;
        } else {
            presionIzquierda = presion;
        }
        notificarObservadores();
    }

    public void restablecer() {
        presionDerecha = 0.0;
        presionIzquierda = 0.0;
        notificarObservadores();
    }

    public double factorActual() {
        double factor = 1.0
                - Constantes.AMPLITUD_INCREMENTO_GATILLO_DERECHO
                + presionDerecha
                        * Constantes.AMPLITUD_INCREMENTO_GATILLO_DERECHO
                - presionIzquierda
                        * Constantes.AMPLITUD_DECREMENTO_GATILLO_IZQUIERDO;
        return Math.max(Constantes.AMPLITUD_MINIMA,
                Math.min(Constantes.AMPLITUD_MAXIMA, factor));
    }

    public double aplicar(double amplitud) {
        if (!Double.isFinite(amplitud)
                || amplitud < Constantes.AMPLITUD_MINIMA
                || amplitud > Constantes.AMPLITUD_MAXIMA) {
            throw new IllegalArgumentException(
                    "La amplitud debe estar entre 0 y 1");
        }
        return Math.min(Constantes.AMPLITUD_MAXIMA,
                amplitud * factorActual());
    }

    public void agregarObservador(Runnable observador) {
        observadores.addIfAbsent(
                Objects.requireNonNull(observador, "observador"));
    }

    private void notificarObservadores() {
        RuntimeException falloPrincipal = null;
        for (Runnable observador : observadores) {
            try {
                observador.run();
            } catch (RuntimeException fallo) {
                if (falloPrincipal == null) {
                    falloPrincipal = fallo;
                } else {
                    falloPrincipal.addSuppressed(fallo);
                }
            }
        }
        if (falloPrincipal != null) {
            throw new IllegalStateException(
                    "No se pudieron actualizar todas las salidas de audio",
                    falloPrincipal);
        }
    }
}
