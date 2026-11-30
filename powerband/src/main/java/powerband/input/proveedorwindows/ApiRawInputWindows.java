package powerband.input.proveedorwindows;

import com.sun.jna.ptr.IntByReference;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.win32.StdCallLibrary;

public interface ApiRawInputWindows extends StdCallLibrary {

    int GetRawInputDeviceList(
            WinUser.RAWINPUTDEVICELIST[] dispositivos,
            IntByReference cantidad,
            int tamanio);

    int GetRawInputDeviceInfoW(
            com.sun.jna.Pointer dispositivo,
            int comando,
            com.sun.jna.Pointer datos,
            IntByReference tamanio);
}
