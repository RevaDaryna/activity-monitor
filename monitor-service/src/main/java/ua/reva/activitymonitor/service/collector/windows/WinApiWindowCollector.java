package ua.reva.activitymonitor.service.collector.windows;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ua.reva.activitymonitor.service.collector.WindowCollector;
import ua.reva.activitymonitor.service.collector.WindowInfo;

/**
 * Інформація про вікна через функції Windows (бібліотека JNA).
 *
 * GetForegroundWindow повертає активне вікно, EnumWindows перебирає всі вікна верхнього рівня.
 * Ім'я процесу визначаємо за ідентифікатором процесу (PID), який належить вікну.
 */
class WinApiWindowCollector implements WindowCollector {

    private static final int MAX_TITLE_LENGTH = 512;
    private static final int MAX_PATH_LENGTH = 1024;
    private static final int WS_EX_TOOLWINDOW = 0x00000080;
    private static final String UNKNOWN_PROCESS = "unknown";

    private final User32 user32 = User32.INSTANCE;
    private final Kernel32 kernel32 = Kernel32.INSTANCE;

    @Override
    public Optional<WindowInfo> activeWindow() {
        HWND hwnd = user32.GetForegroundWindow();
        if (hwnd == null) {
            return Optional.empty(); // наприклад, на екрані блокування
        }
        return Optional.of(describe(hwnd));
    }

    @Override
    public List<WindowInfo> topLevelWindows() {
        List<WindowInfo> result = new ArrayList<>();
        user32.EnumWindows((hwnd, data) -> {
            if (isUserWindow(hwnd)) {
                result.add(describe(hwnd));
            }
            return true; // true = продовжувати перебір
        }, null);
        return result;
    }

    /** Відкидаємо невидимі, безіменні та службові вікна (панелі інструментів тощо). */
    private boolean isUserWindow(HWND hwnd) {
        if (!user32.IsWindowVisible(hwnd) || user32.GetWindowTextLength(hwnd) == 0) {
            return false;
        }
        int exStyle = user32.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE);
        return (exStyle & WS_EX_TOOLWINDOW) == 0;
    }

    private WindowInfo describe(HWND hwnd) {
        char[] titleBuffer = new char[MAX_TITLE_LENGTH];
        int length = user32.GetWindowText(hwnd, titleBuffer, titleBuffer.length);
        String title = new String(titleBuffer, 0, length);

        IntByReference pid = new IntByReference();
        user32.GetWindowThreadProcessId(hwnd, pid);

        long handle = Pointer.nativeValue(hwnd.getPointer());
        return new WindowInfo(handle, processName(pid.getValue()), title);
    }

    /** Повертає ім'я виконуваного файлу процесу, наприклад "chrome.exe". */
    private String processName(int pid) {
        WinNT.HANDLE process = kernel32.OpenProcess(WinNT.PROCESS_QUERY_LIMITED_INFORMATION, false, pid);
        if (process == null) {
            return UNKNOWN_PROCESS; // немає прав (наприклад, системний процес)
        }
        try {
            char[] pathBuffer = new char[MAX_PATH_LENGTH];
            IntByReference size = new IntByReference(pathBuffer.length);
            if (!kernel32.QueryFullProcessImageName(process, 0, pathBuffer, size)) {
                return UNKNOWN_PROCESS;
            }
            String fullPath = new String(pathBuffer, 0, size.getValue());
            return fullPath.substring(fullPath.lastIndexOf('\\') + 1);
        } finally {
            kernel32.CloseHandle(process);
        }
    }
}
