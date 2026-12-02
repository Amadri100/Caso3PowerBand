package powerband.archivos;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;

import powerband.comandos.TipoAccion;
import powerband.sintetizadores.IdSintetizador;
import powerband.util.Constantes;
import powerband.excepciones.ArgumentoInvalidoException;
import powerband.excepciones.tipos.TipoErrorArgumento;
import powerband.excepciones.ConstantesExcepciones;

public final class ComandoGrabado {

    private final long tiempoRelativoMillis;
    private final IdSintetizador idSintetizador;
    private final TipoAccion tipoAccion;
    private final double[] parametros;
    private final boolean formatoConVoz;
    private final long identificadorVoz;

    public ComandoGrabado(long tiempoRelativoMillis,
            IdSintetizador idSintetizador, TipoAccion tipoAccion,
            double[] parametros) {
        this(tiempoRelativoMillis, idSintetizador, tipoAccion,
                parametros, false, 0);
    }

    public ComandoGrabado(long tiempoRelativoMillis,
            IdSintetizador idSintetizador, TipoAccion tipoAccion,
            double[] parametros, long identificadorVoz) {
        this(tiempoRelativoMillis, idSintetizador, tipoAccion,
                parametros, true, identificadorVoz);
    }

    private ComandoGrabado(long tiempoRelativoMillis,
            IdSintetizador idSintetizador, TipoAccion tipoAccion,
            double[] parametros, boolean formatoConVoz, long identificadorVoz) {
        if (tiempoRelativoMillis < 0) {
            throw ArgumentoInvalidoException.tiempoRelativoNegativo();
        }
        this.tiempoRelativoMillis = tiempoRelativoMillis;
        this.idSintetizador = Objects.requireNonNull(
                idSintetizador, "idSintetizador");
        this.tipoAccion = Objects.requireNonNull(tipoAccion, "tipoAccion");
        Objects.requireNonNull(parametros, "parametros");
        if (parametros.length > (formatoConVoz
                ? Constantes.MAXIMO_PARAMETROS_COMANDO_CON_VOZ
                : Constantes.MAXIMO_PARAMETROS_COMANDO)) {
            rechazarCantidadParametros(parametros.length, formatoConVoz
                    ? Constantes.MAXIMO_PARAMETROS_COMANDO_CON_VOZ
                    : Constantes.MAXIMO_PARAMETROS_COMANDO);
        }
        if (formatoConVoz && (tipoAccion == TipoAccion.PUNTUAL
                ? identificadorVoz != 0 : identificadorVoz <= 0)) {
            throw new IllegalArgumentException(
                    "Identificador de voz inválido para la acción grabada");
        }
        this.parametros = parametros.clone();
        this.formatoConVoz = formatoConVoz;
        this.identificadorVoz = identificadorVoz;
    }

    public long tiempoRelativoMillis() {
        return tiempoRelativoMillis;
    }

    public IdSintetizador idSintetizador() {
        return idSintetizador;
    }

    public TipoAccion tipoAccion() {
        return tipoAccion;
    }

    public double[] parametros() {
        return parametros.clone();
    }

    public boolean formatoConVoz() {
        return formatoConVoz;
    }

    public long identificadorVoz() {
        return identificadorVoz;
    }

    public byte[] serializar() {
        ByteBuffer buffer = ByteBuffer.allocate(
                Constantes.TAMANO_COMANDO_GRABADO)
                .order(Constantes.ORDEN_BYTES_PROGRAMA);
        buffer.putLong(tiempoRelativoMillis);
        buffer.put((byte) idSintetizador.codigo());
        buffer.put((byte) (tipoAccion.codigo()
                | (formatoConVoz ? Constantes.MARCA_COMANDO_CON_VOZ : 0)));
        buffer.put((byte) parametros.length);
        int limite = formatoConVoz ? Constantes.MAXIMO_PARAMETROS_COMANDO_CON_VOZ
                : Constantes.MAXIMO_PARAMETROS_COMANDO;
        for (int indice = 0; indice < limite; indice++) {
            buffer.putDouble(indice < parametros.length
                    ? parametros[indice] : 0.0);
        }
        if (formatoConVoz) {
            buffer.putLong(identificadorVoz);
        }
        return buffer.array();
    }

    public static ComandoGrabado desdeBytes(byte[] datos) {
        Objects.requireNonNull(datos, "datos");
        if (datos.length != Constantes.TAMANO_COMANDO_GRABADO) {
            throw ArgumentoInvalidoException.detalle(
                    TipoErrorArgumento.TAMANO_REGISTRO_INVALIDO,
                    String.format(ConstantesExcepciones.MSG_COMANDO_LONGITUD,
                            Constantes.TAMANO_COMANDO_GRABADO));
        }

        ByteBuffer buffer = ByteBuffer.wrap(datos)
                .order(Constantes.ORDEN_BYTES_PROGRAMA);
        long tiempoRelativoMillis = buffer.getLong();
        int codigoSintetizador = Byte.toUnsignedInt(buffer.get());
        int codigoAccion = Byte.toUnsignedInt(buffer.get());
        boolean formatoConVoz =
                (codigoAccion & Constantes.MARCA_COMANDO_CON_VOZ) != 0;
        codigoAccion &= ~Constantes.MARCA_COMANDO_CON_VOZ;
        int cantidadParametros = Byte.toUnsignedInt(buffer.get());
        int limite = formatoConVoz ? Constantes.MAXIMO_PARAMETROS_COMANDO_CON_VOZ
                : Constantes.MAXIMO_PARAMETROS_COMANDO;
        if (cantidadParametros > limite) {
            rechazarCantidadParametros(cantidadParametros, limite);
        }

        double[] parametros = new double[cantidadParametros];
        for (int indice = 0;
                indice < limite; indice++) {
            double parametro = buffer.getDouble();
            if (indice < cantidadParametros) {
                parametros[indice] = parametro;
            } else if (parametro != 0.0) {
                throw ArgumentoInvalidoException.parametrosNoUtilizados();
            }
        }

        IdSintetizador idSintetizador =
                IdSintetizador.desdeCodigo(codigoSintetizador);
        TipoAccion tipoAccion = TipoAccion.desdeCodigo(codigoAccion);
        long identificadorVoz = formatoConVoz ? buffer.getLong() : 0;
        return new ComandoGrabado(tiempoRelativoMillis,
                idSintetizador, tipoAccion, parametros,
                formatoConVoz, identificadorVoz);
    }

    private static void rechazarCantidadParametros(int cantidad, int limite) {
        throw ArgumentoInvalidoException.parametrosExceso(
                limite, cantidad);
    }

    @Override
    public String toString() {
        return "ComandoGrabado{tiempoRelativoMillis=" + tiempoRelativoMillis
                + ", idSintetizador=" + idSintetizador
                + ", tipoAccion=" + tipoAccion
                + ", parametros=" + Arrays.toString(parametros) + '}';
    }
}
