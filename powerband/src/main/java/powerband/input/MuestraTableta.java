package powerband.input;

import powerband.util.Constantes;

public record MuestraTableta(double posicionX,
                             double posicionY,
                             double presion) {

    public MuestraTableta {
        validar("posicionX", posicionX);
        validar("posicionY", posicionY);
        validar("presion", presion);
    }

    public static MuestraTableta desdeSuperficie(
            double posicionX,
            double posicionY,
            double presion,
            int ancho,
            int alto) {
        if (ancho <= 0 || alto <= 0) {
            throw new IllegalArgumentException(
                    "El area de trabajo de la tableta debe tener dimensiones positivas");
        }
        if (!Double.isFinite(posicionX) || posicionX < 0.0
                || posicionX > ancho) {
            throw new IllegalArgumentException(
                    "La posicionX de la tableta esta fuera del area");
        }
        if (!Double.isFinite(posicionY) || posicionY < 0.0
                || posicionY > alto) {
            throw new IllegalArgumentException(
                    "La posicionY de la tableta esta fuera del area");
        }
        return new MuestraTableta(
                posicionX / ancho,
                posicionY / alto,
                presion);
    }

    private static void validar(String nombre, double valor) {
        if (!Double.isFinite(valor)) {
            throw new IllegalArgumentException(
                    "El " + nombre + " de la tableta debe ser finito");
        }
        if (valor < Constantes.VALOR_MUSICAL_MINIMO
                || valor > Constantes.VALOR_MUSICAL_MAXIMO) {
            throw new IllegalArgumentException(
                    "El " + nombre
                            + " de la tableta debe estar entre 0 y 1");
        }
    }
}
