package io.github.devmrko.companion.service;

import io.github.devmrko.companion.adapter.ServiceReleaseStore;
import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.domain.ServiceReleases.*;
import io.github.devmrko.companion.port.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ServiceReleaseAutomationTest {
    @TempDir Path directory;
    final String repo = "https://github.com/owner/app", sha = "a".repeat(40), operation = "00000000-0000-0000-0000-000000000001";
    final Connection actor = new Connection("P", "T", "U", "r", "label", false);
    final DeploymentOperations.Context context = new DeploymentOperations.Context(actor, "r", "comp", "browser");
    final ServiceReleaseCatalog github = mock(ServiceReleaseCatalog.class);
    final OperatingServices services = mock(OperatingServices.class);
    final CloudConnection cloud = mock(CloudConnection.class);
    final MutableClock clock = new MutableClock();
    final OperatingServices.Entry entry = new OperatingServices.Entry(null, null, "connection", "cluster", "", List.of(), "revision");
    ServiceReleaseStore store; ServiceReleaseAutomation automation;
    final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-11-30T00:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return now; }
    }
    Published release(long id, String tag, boolean pre) { return new Published(id, tag, clock.instant(), pre, repo + "/releases/tag/" + tag); }
    Check check(long id, String name, String state, String conclusion) { return new Check(id, name, sha, "github-actions", state, conclusion, "report", repo + "/actions/runs/1"); }
    OperatingServices.Release nativeRelease(String state) { return new OperatingServices.Release(operation, entry, sha, "arm", "deploy", state, ""); }
    ArmBuilds.Run build(String state) { return new ArmBuilds.Run("arm", state, "test", "image", "registry", "sha256:" + "b".repeat(64), "failure", "", ""); }
    @BeforeEach void fixtures() {
        store = new ServiceReleaseStore(directory.toString()); automation = new ServiceReleaseAutomation(store, github, services, cloud, clock);
        when(cloud.connect("P")).thenReturn(actor); when(services.get(any(), eq("app"))).thenReturn(entry);
        when(github.repository(repo)).thenReturn(repo); when(github.published(repo)).thenReturn(List.of(release(1, "v1.0.0", false)));
        when(github.commit(anyString(), anyString())).thenReturn(sha);
        when(github.checks(repo, sha)).thenReturn(List.of(check(1, "test", "completed", "success"), check(2, "security", "completed", "success")));
        when(services.prepareReleaseBuild(any(), eq("app"), anyString(), eq(sha))).thenReturn(new OperatingServices.BuildPlan(entry, sha, null));
        when(services.build(any(), any())).thenReturn(nativeRelease("BUILDING"));
        when(services.status(any(), eq(operation))).thenReturn(new OperatingServices.Status(nativeRelease("BUILDING"), build("SUCCEEDED"), null));
        when(services.prepareDeploy(any(), eq(operation))).thenReturn(new OperatingServices.DeployPlan(nativeRelease("BUILDING"), null, "fp"));
        when(services.deploy(any(), any())).thenReturn(nativeRelease("DEPLOYED"));
    }
    Snapshot configure(boolean enabled, boolean pre) { return automation.configure(context, "app", repo, pre, "test, security", enabled, true); }
    Snapshot snapshot() { return automation.view(context, "app").orElseThrow(); }
    Attempt latest() { return snapshot().attempts().getFirst(); }
    void newer() { clock.now = clock.now.plusSeconds(60); when(github.published(repo)).thenReturn(List.of(release(2, "v1.1.0", false))); }
    void tick() { automation.poll(context, "app"); }
    @Test void publishedVersionRunsOnceThroughChecksBuildAndDeployment() {
        configure(true, false); tick(); assertTrue(snapshot().attempts().isEmpty());
        newer(); tick(); assertEquals("CHECKING", latest().state());
        tick(); assertEquals("BUILDING", latest().state()); assertEquals(sha, latest().commit());
        tick(); assertEquals("DEPLOYING", latest().state());
        when(services.status(any(), eq(operation))).thenReturn(new OperatingServices.Status(nativeRelease("DEPLOYED"), build("SUCCEEDED"), new DeploymentRuns.Run("deploy", "app", "SUCCEEDED", "Ready")));
        tick(); assertEquals("VERIFIED", latest().state()); assertTrue(latest().message().contains("업무 검증은 별도"));
        tick(); tick(); verify(services, times(1)).build(any(), any()); verify(services, times(1)).deploy(any(), any());
    }
    @Test void pausedPolicyDoesNotReadCredentialsOrStartWork() {
        configure(false, false); newer(); tick(); verifyNoInteractions(cloud); verify(services, never()).build(any(), any());
    }
    @Test void missingFailedSkippedAndForeignChecksNeverAuthorizeBuild() {
        configure(true, false); newer(); tick();
        when(github.checks(repo, sha)).thenReturn(List.of(check(1, "test", "completed", "skipped"), new Check(2, "security", sha, "other-app", "completed", "success", "", "")));
        tick(); assertEquals("WAITING_CHECKS", latest().state()); assertEquals("missing", latest().checks().get(1).status());
        when(github.checks(repo, sha)).thenReturn(List.of(check(3, "test", "completed", "success"), check(4, "security", "completed", "failure")));
        tick(); assertEquals("WAITING_CHECKS", latest().state()); verify(services, never()).prepareReleaseBuild(any(), anyString(), anyString(), anyString());
        when(github.checks(repo, sha)).thenReturn(List.of(check(1, "test", "completed", "success"), check(5, "test", "in_progress", ""), check(4, "security", "completed", "success")));
        tick(); assertEquals("in_progress", latest().checks().getFirst().status()); verify(services, never()).build(any(), any());
    }
    @Test void wrongCommitCheckIsMissingAndLaterRerunCanProceed() {
        configure(true, false); newer(); tick();
        when(github.checks(repo, sha)).thenReturn(List.of(new Check(10, "test", "b".repeat(40), "github-actions", "completed", "success", "", ""), check(2, "security", "completed", "success")));
        tick(); assertEquals("missing", latest().checks().getFirst().status());
        when(github.checks(repo, sha)).thenReturn(List.of(check(11, "test", "completed", "success"), check(12, "security", "completed", "success")));
        tick(); assertEquals("BUILDING", latest().state());
    }
    @Test void sourceMirrorMismatchWaitsWithoutStartingAndChangedTagStops() {
        configure(true, false); newer(); tick();
        when(services.prepareReleaseBuild(any(), anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("tag absent"));
        tick(); assertEquals("WAITING_SOURCE", latest().state()); verify(services, never()).build(any(), any());
        when(github.commit(repo, "v1.1.0")).thenReturn("b".repeat(40));
        tick(); assertEquals("BLOCKED", latest().state()); assertFalse(snapshot().settings().enabled());
    }
    @Test void changedServiceRevisionNeverBuildsAndNeedsNewConsent() {
        configure(true, false); newer(); tick();
        when(services.get(any(), eq("app"))).thenReturn(new OperatingServices.Entry(null, null, "", "", "", List.of(), "changed"));
        tick(); assertEquals("BLOCKED", latest().state()); assertThrows(RuntimeException.class, () -> automation.enabled(context, "app", true, true)); verify(services, never()).build(any(), any());
    }
    @Test void serviceChangeDuringPlanningIsCaughtBeforeMutation() {
        configure(true, false); newer(); tick();
        var changed = new OperatingServices.Entry(null, null, "", "", "", List.of(), "changed");
        when(services.prepareReleaseBuild(any(), anyString(), anyString(), anyString())).thenReturn(new OperatingServices.BuildPlan(changed, sha, null));
        tick(); assertEquals("BLOCKED", latest().state()); verify(services, never()).build(any(), any());
    }
    @Test void ambiguousBuildSubmissionSurvivesRestartAndCannotRetry() {
        configure(true, false); newer(); tick(); when(services.build(any(), any())).thenThrow(new IllegalStateException("response lost token=private"));
        tick(); assertEquals("UNKNOWN", latest().state()); assertFalse(latest().message().contains("private")); assertFalse(snapshot().settings().enabled());
        automation = new ServiceReleaseAutomation(new ServiceReleaseStore(directory.toString()), github, services, cloud, clock);
        tick(); assertThrows(RuntimeException.class, () -> automation.enabled(context, "app", true, true)); verify(services, times(1)).build(any(), any());
    }
    @Test void crashAfterDurableClaimIsUnknownOnRestart() {
        configure(true, false); newer(); tick(); when(services.build(any(), any())).thenThrow(new AssertionError("process exit"));
        assertThrows(AssertionError.class, this::tick); assertEquals("BUILD_SUBMITTING", latest().state());
        automation = new ServiceReleaseAutomation(store, github, services, cloud, clock); tick();
        assertEquals("UNKNOWN", latest().state()); verify(services, times(1)).build(any(), any());
    }
    @Test void ambiguousDeployNeverReissuesAndReportsRemainAvailable() {
        configure(true, false); newer(); tick(); tick(); when(services.deploy(any(), any())).thenThrow(new IllegalStateException("lost")); tick();
        assertEquals("UNKNOWN", latest().state()); assertEquals(2, latest().checks().size()); tick(); verify(services, times(1)).deploy(any(), any());
    }
    @Test void failedBuildDoesNotDeployAndDoesNotRetrySameVersion() {
        configure(true, false); newer(); tick(); tick();
        when(services.status(any(), eq(operation))).thenReturn(new OperatingServices.Status(nativeRelease("BUILDING"), build("FAILED"), null));
        tick(); assertEquals("FAILED", latest().state()); tick(); verify(services, times(1)).build(any(), any()); verify(services, never()).deploy(any(), any());
    }
    @Test void checksAndPublishedReleaseAreRevalidatedAfterBuild() {
        configure(true, false); newer(); tick(); tick();
        when(github.checks(repo, sha)).thenReturn(List.of(check(9, "test", "completed", "failure"), check(2, "security", "completed", "success")));
        tick(); verify(services, never()).deploy(any(), any()); assertEquals("BUILDING", latest().state());
        when(github.published(repo)).thenReturn(List.of()); tick(); assertEquals("BLOCKED", latest().state()); verify(services, never()).deploy(any(), any());
    }
    @Test void realProfileIdentityMustStillMatchOwner() {
        configure(true, false); newer(); when(cloud.connect("P")).thenReturn(new Connection("P", "other", "U", "r", "", false));
        tick(); assertTrue(snapshot().attempts().isEmpty()); verify(services, never()).build(any(), any());
    }
    @Test void prereleaseAndDowngradeFiltersUseSemverInsteadOfPublicationOrder() {
        configure(true, false); clock.now = clock.now.plusSeconds(60);
        when(github.published(repo)).thenReturn(List.of(release(2, "v0.9.9", false), release(3, "v2.0.0-rc.1", true), release(4, "v1.0.0+rebuilt", false)));
        tick(); assertTrue(snapshot().attempts().isEmpty());
        configure(true, true); newer(); when(github.published(repo)).thenReturn(List.of(release(5, "v2.0.0", false)));
        tick(); assertEquals("v2.0.0", latest().release().tag());
    }
    @Test void waitingAndActiveOperationsHaveAnOverallDeadline() {
        configure(true, false); newer(); tick(); clock.now = clock.now.plus(Duration.ofHours(25)); tick();
        assertEquals("UNKNOWN", latest().state()); assertFalse(snapshot().settings().enabled()); verify(services, never()).build(any(), any());
    }
    @Test void otherOwnerCannotSeeOrRunPolicyAndEnablingRequiresConsent() {
        configure(true, false);
        var other = new DeploymentOperations.Context(new Connection("P", "T", "other", "r", "", false), "r", "comp", "session");
        assertTrue(automation.view(other, "app").isEmpty());
        assertThrows(RuntimeException.class, () -> automation.configure(context, "app", repo, false, "test", true, false));
        assertThrows(RuntimeException.class, () -> automation.configure(context, "app", repo, false, "", false, false));
    }
    @Test void filesystemLockPreventsAnotherProcessInstanceFromSubmittingSameAttempt() throws Exception {
        configure(true, false); newer(); tick(); var entered = new CountDownLatch(1); var finish = new CountDownLatch(1);
        when(services.build(any(), any())).thenAnswer(call -> { entered.countDown(); assertTrue(finish.await(5, TimeUnit.SECONDS)); return nativeRelease("BUILDING"); });
        var executor = Executors.newSingleThreadExecutor();
        try {
            var first = executor.submit(this::tick); assertTrue(entered.await(5, TimeUnit.SECONDS));
            var other = new ServiceReleaseAutomation(new ServiceReleaseStore(directory.toString()), github, services, cloud, clock);
            assertThrows(IllegalStateException.class, () -> other.poll(context, "app"));
            finish.countDown(); first.get(5, TimeUnit.SECONDS); verify(services, times(1)).build(any(), any());
        } finally { finish.countDown(); executor.shutdownNow(); }
    }
}
