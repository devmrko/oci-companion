package io.github.devmrko.companion.port;

import io.github.devmrko.companion.domain.Models.Connection;
import java.time.Instant;
import java.util.List;

/** Read-only native alarm observations, shared by web and future operational tools. */
public interface MonitoringAlarms {
    record Suppression(String state, Instant from, Instant until) {}
    record Evaluation(String id, String name, String severity, String state,
                      Instant triggeredAt, Suppression suppression) {}
    record Snapshot(Instant observedAt, List<Evaluation> alarms, String nextPage) {
        public Snapshot { alarms = List.copyOf(alarms); }
        public long firing() { return alarms.stream().filter(a -> a.state().equals("FIRING")).count(); }
        public long suppressed() { return alarms.stream().filter(a -> a.suppression().state().equals("ACTIVE")).count(); }
    }
    record Rule(Instant observedAt, String id, String name, String lifecycle, String enabled,
                String namespace, String query, String metricCompartment, boolean subtree,
                String pendingDuration, String repeatDuration, List<String> destinations,
                Evaluation evaluation, String evaluationNotice) {
        public Rule { destinations = List.copyOf(destinations); }
    }
    Snapshot list(Connection connection, String region, String compartment, String state, String page);
    Rule inspect(Connection connection, String region, String compartment, String alarm);
}
