package io.github.devmrko.companion.preview;

import io.github.devmrko.companion.Application;
import io.github.devmrko.companion.domain.ServiceReleases.*;
import io.github.devmrko.companion.port.*;
import io.github.devmrko.companion.service.OperatingServices;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Real orchestration and persistence, fake release/build/deployment providers; no cloud writes. */
public class ServiceReleasePreview {
    public static void main(String[] args) {
        var app = new SpringApplication(Application.class, OperationsPreview.Fixtures.class, Fixtures.class);
        app.setAdditionalProfiles("demo", "ui-preview");
        app.setDefaultProperties(Map.of("server.servlet.session.cookie.name", "OCI_RELEASE_PREVIEW"));
        app.run(args);
    }
    @TestConfiguration
    static class Fixtures {
        static final String REPO = "https://github.com/preview/orders", SHA = "a".repeat(40), RUN = "00000000-0000-0000-0000-000000000001";
        static final AtomicBoolean deployed = new AtomicBoolean();
        static OperatingServices.Entry entry() {
            var registration = new OperatingServices.Registration("orders", "source", "main", "arm", "environment", "pipeline", "Dockerfile", "pytest", "", 0);
            var input = new OkeDeploymentSetup.Input("environment", "registry", "image", "orders", "preview", "apps", "orders", "arm64", 1, 100, 512, 8080, "/readyz", "", "pull", "", "", true);
            return new OperatingServices.Entry(registration, input, "preview-app", "cluster", "", List.of(), "revision");
        }
        static OperatingServices.Release release(String state) { return new OperatingServices.Release(RUN, entry(), SHA, "build", deployed.get() ? "deployment" : "", state, ""); }
        @Bean @Primary OperatingServices releaseServices() {
            var services = mock(OperatingServices.class);
            when(services.get(any(), eq("orders"))).thenReturn(entry()); when(services.list(any())).thenReturn(List.of(entry()));
            when(services.commits(any(), any())).thenReturn(List.of()); when(services.recent(any(), anyString())).thenReturn(List.of());
            when(services.prepareReleaseBuild(any(), eq("orders"), anyString(), eq(SHA))).thenReturn(new OperatingServices.BuildPlan(entry(), SHA, null));
            when(services.build(any(), any())).thenReturn(release("BUILDING"));
            when(services.prepareDeploy(any(), eq(RUN))).thenReturn(new OperatingServices.DeployPlan(release("BUILDING"), null, "fingerprint"));
            when(services.deploy(any(), any())).thenAnswer(call -> { deployed.set(true); return release("DEPLOYED"); });
            when(services.status(any(), eq(RUN))).thenAnswer(call -> new OperatingServices.Status(release(deployed.get() ? "DEPLOYED" : "BUILDING"),
                    new ArmBuilds.Run("build", "SUCCEEDED", "complete", "image", "registry", "sha256:" + "b".repeat(64), "", "", ""),
                    deployed.get() ? new DeploymentRuns.Run("deployment", "orders", "SUCCEEDED", "샘플 digest·Ready 확인") : null));
            return services;
        }
        @Bean @Primary ServiceReleaseCatalog releaseCatalog() {
            return new ServiceReleaseCatalog() {
                final AtomicInteger listings = new AtomicInteger(), checks = new AtomicInteger();
                public String repository(String url) { if (!REPO.equals(url)) throw new IllegalArgumentException("샘플 저장소 주소를 사용하세요: " + REPO); return REPO; }
                public List<Published> published(String repository) {
                    if (listings.incrementAndGet() == 1) return List.of(new Published(1, "v1.0.0", Instant.now().minusSeconds(3600), false, REPO + "/releases/tag/v1.0.0"));
                    return List.of(new Published(2, "v1.1.0", Instant.now(), false, REPO + "/releases/tag/v1.1.0"));
                }
                public String commit(String repository, String tag) { return SHA; }
                public List<Check> checks(String repository, String commit) {
                    boolean ready = checks.incrementAndGet() > 1;
                    return List.of(new Check(1, "test", SHA, "github-actions", ready ? "completed" : "in_progress", ready ? "success" : "", "샘플 · 테스트 보고서\n<script>문자열은 실행하지 않습니다.</script>", REPO + "/actions/runs/1"),
                            new Check(2, "security", SHA, "github-actions", "completed", "success", "샘플 · 보안 검사 요약", REPO + "/actions/runs/2"));
                }
            };
        }
    }
}
