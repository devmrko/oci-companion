package io.github.devmrko.companion.preview;

import io.github.devmrko.companion.Application;
import io.github.devmrko.companion.adapter.AgentConnectionRegistry;
import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.port.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Local UI fixture. Test classpath only; no OCI config or provider endpoints are used. */
public class OperationsPreview {
    static final Connection CONNECTION = new Connection("UI-PREVIEW", "preview-tenancy", "preview-user", "ap-seoul-1", "UI 검증 데이터", false);
    static final String ID = "ocid1.alarm.oc1..previewfiring";
    public static void main(String[] args) {
        var app = new SpringApplication(Application.class, Fixtures.class);
        app.setAdditionalProfiles("demo", "ui-preview");
        app.run(args);
    }
    @TestConfiguration
    static class Fixtures {
        @Bean @Primary CloudConnection previewConnection() {
            var cloud = mock(CloudConnection.class);
            when(cloud.profiles()).thenReturn(List.of("UI-PREVIEW"));
            when(cloud.connect("UI-PREVIEW")).thenReturn(CONNECTION);
            return cloud;
        }
        @Bean @Primary BuildHistory previewBuilds() {
            var builds = mock(BuildHistory.class);
            when(builds.pipelines(any(), anyString(), anyString())).thenReturn(List.of(new BuildHistory.Pipeline("preview-pipeline", "주문 API", "ACTIVE")));
            when(builds.runs(any(), anyString(), anyString(), anyString())).thenReturn(List.of());
            when(builds.executionContext(any(), anyString(), anyString(), anyString(), anyString())).thenReturn(Map.of());
            return builds;
        }
        @Bean @Primary AgentConnectionRegistry previewApps() {
            var registry = mock(AgentConnectionRegistry.class);
            var settings = new AtomicReference<>(new ObservabilitySetup.Settings("signoz", "https://analysis.example.invalid", "https://collector.example.invalid:4318", "orders-api", "java"));
            java.util.function.Supplier<AgentConnectionRegistry.Registration> app = () -> new AgentConnectionRegistry.Registration(
                "preview-app", "주문 API", "검증", "spring-actuator-v1", "http://127.0.0.1:1", "none",
                CONNECTION.profile(), CONNECTION.tenancy(), CONNECTION.user(), "ap-seoul-1", "preview-tenancy", List.of(), settings.get());
            when(registry.list(any(), anyString(), anyString())).thenReturn(List.of(app.get()));
            when(registry.credentials(any(), anyString(), anyString())).thenReturn(List.of());
            when(registry.get(any(), anyString(), anyString(), eq("preview-app"))).thenAnswer(i -> app.get());
            doAnswer(i -> { settings.set(i.getArgument(4)); return null; }).when(registry).observability(any(), anyString(), anyString(), eq("preview-app"), any());
            return registry;
        }
        @Bean @Primary MonitoringAlarms previewAlarms() {
            return new MonitoringAlarms() {
                Evaluation sample(String id, String name, String state, Suppression suppression) {
                    return new Evaluation(id, name, "CRITICAL", state, Instant.now().minusSeconds(90), suppression);
                }
                public Snapshot list(Connection c, String r, String compartment, String state, String page) {
                    if (page.equals("preview-error")) throw new IllegalArgumentException("UI preview read failure");
                    if (!page.isEmpty()) return new Snapshot(Instant.now(), List.of(), "");
                    var rows = List.of(
                        sample(ID, "주문 API · 오류율 임계값 초과", "FIRING", new Suppression("ACTIVE", Instant.now().minusSeconds(180), Instant.now().plusSeconds(600))),
                        sample("ocid1.alarm.oc1..previewok", "주문 API · 응답시간", "OK", new Suppression("NONE", null, null)),
                        sample("ocid1.alarm.oc1..previewunknown", "배치 처리량 · 상태 미확인", "UNKNOWN", new Suppression("SCHEDULED", Instant.now().plusSeconds(60), Instant.now().plusSeconds(600))));
                    return new Snapshot(Instant.now(), rows.stream().filter(x -> state.equals("ALL") || state.equals(x.state())).toList(), "preview-empty");
                }
                public Rule inspect(Connection c, String r, String compartment, String id) {
                    var evaluation = sample(id, "주문 API · 오류율 임계값 초과", "FIRING", new Suppression("ACTIVE", Instant.now().minusSeconds(180), Instant.now().plusSeconds(600)));
                    return new Rule(Instant.now(), id, evaluation.name(), "ACTIVE", "ENABLED", "orders_api", "HttpErrors[1m].grouping().mean() > 1", "preview-tenancy", false, "PT5M", "PT30M", List.of("ocid1.onstopic.oc1..previewnotificationdestination"), evaluation, "UI 검증 데이터 · 실제 OCI 평가 결과가 아닙니다.");
                }
            };
        }
    }
    @ControllerAdvice @Profile("ui-preview")
    static class Notice {
        @ModelAttribute void previewNotice(Model model) {
            model.addAttribute("message", "UI 검증용 샘플 데이터입니다. 실제 OCI 조회·빌드·배포·알림은 실행하지 않습니다.");
        }
    }
}
