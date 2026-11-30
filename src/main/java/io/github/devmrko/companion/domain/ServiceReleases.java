package io.github.devmrko.companion.domain;

import io.github.devmrko.companion.domain.Models.Connection;
import java.time.Instant;
import java.util.List;

public final class ServiceReleases {
    private ServiceReleases() {}
    public record Scope(Connection connection, String region, String compartment) {}
    public record Settings(Scope scope, String service, String serviceRevision, String repository,
                           boolean enabled, boolean prereleases, List<String> requiredChecks,
                           String baseline, Instant enabledAt) {}
    public record Published(long id, String tag, Instant publishedAt, boolean prerelease, String url) {}
    public record Check(long id, String name, String commit, String provider, String status,
                        String conclusion, String summary, String url) {}
    public record Attempt(String id, Published release, String commit, String state, String operation,
                          List<Check> checks, String digest, String message, Instant startedAt, Instant updatedAt) {}
    public record Snapshot(String id, Settings settings, List<Attempt> attempts, Instant checkedAt, String notice) {}
}
