package powerband.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConstantesNotasTest {

    @Test
    void representaNotasUsadasPorLaAplicacion() {
        assertEquals(36, ConstantesNotas.DO2);
        assertEquals(48, ConstantesNotas.DO3);
        assertEquals(60, ConstantesNotas.DO4);
        assertEquals(62, ConstantesNotas.RE4);
        assertEquals(64, ConstantesNotas.MI4);
        assertEquals(72, ConstantesNotas.DO5);
    }
}
