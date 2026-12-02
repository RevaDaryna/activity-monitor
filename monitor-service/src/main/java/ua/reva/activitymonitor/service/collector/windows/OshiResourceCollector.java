package ua.reva.activitymonitor.service.collector.windows;

import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import ua.reva.activitymonitor.service.collector.ResourceCollector;
import ua.reva.activitymonitor.service.collector.ResourceUsage;

/**
 * Знімає завантаження процесора і пам'яті через бібліотеку OSHI.
 *
 * Завантаження CPU не можна виміряти "в одну мить": воно рахується як частка часу,
 * яку процесор був зайнятий між двома вимірами. Тому ми зберігаємо "тіки" попереднього
 * виміру і порівнюємо з ними поточні. Перший виклик повертає середнє з моменту створення об'єкта.
 */
class OshiResourceCollector implements ResourceCollector {

    private static final long BYTES_IN_MB = 1024L * 1024L;

    private final CentralProcessor processor;
    private final GlobalMemory memory;
    private long[] previousTicks;

    OshiResourceCollector() {
        SystemInfo systemInfo = new SystemInfo();
        this.processor = systemInfo.getHardware().getProcessor();
        this.memory = systemInfo.getHardware().getMemory();
        this.previousTicks = processor.getSystemCpuLoadTicks();
    }

    @Override
    public synchronized ResourceUsage sample() {
        double cpuLoad = processor.getSystemCpuLoadBetweenTicks(previousTicks); // 0.0 .. 1.0
        previousTicks = processor.getSystemCpuLoadTicks();

        long total = memory.getTotal();
        long used = total - memory.getAvailable();

        double cpuPercent = round1(cpuLoad * 100.0);
        double ramPercent = round1(used * 100.0 / total);
        return new ResourceUsage(cpuPercent, used / BYTES_IN_MB, ramPercent);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
