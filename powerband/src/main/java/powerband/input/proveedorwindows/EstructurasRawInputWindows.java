package powerband.input.proveedorwindows;

import java.util.Arrays;
import java.util.List;

import com.sun.jna.Structure;

public final class EstructurasRawInputWindows {

    private EstructurasRawInputWindows() {
    }

    public static final class RidDeviceInfo extends Structure {
        public int cbSize;
        public int dwType;
        public int dwVendorId;
        public int dwProductId;
        public int dwVersionNumber;
        public short usUsagePage;
        public short usUsage;

        RidDeviceInfo() {
            cbSize = size();
        }

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                    "cbSize",
                    "dwType",
                    "dwVendorId",
                    "dwProductId",
                    "dwVersionNumber",
                    "usUsagePage",
                    "usUsage");
        }
    }
}
