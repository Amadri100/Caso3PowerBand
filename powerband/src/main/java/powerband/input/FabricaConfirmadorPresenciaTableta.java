package powerband.input;

import powerband.input.proveedorwindows.ProveedorIdentidadesWindows;

public final class FabricaConfirmadorPresenciaTableta {

    private FabricaConfirmadorPresenciaTableta() {
    }

    public static ConfirmadorPresenciaTableta crear() {
        if (!Boolean.parseBoolean(
                System.getProperty("powerband.rawinput.enabled", "false"))) {
            return new ConfirmadorPresenciaConservador();
        }
        if (!"Windows 10".equals(System.getProperty("os.name"))
                && !System.getProperty("os.name", "").toLowerCase().startsWith("windows")) {
            return new ConfirmadorPresenciaConservador();
        }
        try {
            Class.forName("com.sun.jna.Native");
            return new ConfirmadorPresenciaRawInputWindows(
                    new ProveedorIdentidadesWindows(),
                    new CorrelacionadorTableta());
        } catch (ClassNotFoundException | LinkageError | RuntimeException fallo) {
            return new ConfirmadorPresenciaConservador();
        }
    }
}
