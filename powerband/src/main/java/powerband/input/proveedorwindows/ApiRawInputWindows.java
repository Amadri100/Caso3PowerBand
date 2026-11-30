package powerband.input.proveedorwindows;

import com.sun.jna.ptr.IntByReference;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.win32.StdCallLibrary;

public interface ApiRawInputWindows extends StdCallLibrary {

    /**
     * Con un arreglo nulo, devuelve la cantidad de dispositivos mediante
     * {@code cantidad}. Con el arreglo asignado, escribe los dispositivos
     * encontrados. El valor -1 indica error; cero puede indicar que no hay
     * dispositivos o que el primer búfer no contiene resultados suficientes.
     */
    int GetRawInputDeviceList(
            WinUser.RAWINPUTDEVICELIST[] dispositivos,
            IntByReference cantidad,
            int tamanio);

    /**
     * Consulta el nombre o la información detallada de un dispositivo.
     * Para obtener el tamaño se pasa {@code datos} como null y la referencia
     * {@code tamanio} recibe la longitud requerida. La segunda llamada usa
     * esa longitud y escribe en el búfer. -1 indica error.
     */
    int GetRawInputDeviceInfoW(
            com.sun.jna.Pointer dispositivo,
            int comando,
            com.sun.jna.Pointer datos,
            IntByReference tamanio);
}
