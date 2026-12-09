package ua.reva.activitymonitor.service.stats.event;

/**
 * Відвідувач подій (Visitor). По одному методу на кожен тип події.
 */
public interface EventVisitor {

    default void visit(ResourceSampleEvent event) {
    }

    default void visit(InputSampleEvent event) {
    }

    default void visit(WindowSessionEvent event) {
    }

    default void visit(IdlePeriodEvent event) {
    }
}
