package ua.reva.activitymonitor.service.collector;

/**
 * Опис вікна верхнього рівня.
 *
 * @param handle      унікальний ідентифікатор вікна в ОС (у Windows це HWND)
 * @param processName ім'я виконуваного файлу процесу, наприклад "chrome.exe"
 * @param title       заголовок вікна
 */
public record WindowInfo(long handle, String processName, String title) {
}
