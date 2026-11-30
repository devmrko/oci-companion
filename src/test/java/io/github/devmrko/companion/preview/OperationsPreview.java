package io.github.devmrko.companion.preview;

import io.github.devmrko.companion.Application;
import io.github.devmrko.companion.adapter.AgentConnectionRegistry;
import io.github.devmrko.companion.adapter.AgentHealth;
import io.github.devmrko.companion.adapter.OkeWorkloadHealth;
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
        @Bean @Primary AgentHealth previewHealth() {
            var health=mock(AgentHealth.class);
            when(health.check(any(),anyString(),anyString(),anyString())).thenReturn(new AgentHealth.Status("UP","2.8.1",Instant.now().toString()));
            return health;
        }
        @Bean @Primary OkeWorkloadHealth previewWorkloads() {
            var workloads=mock(OkeWorkloadHealth.class);
            when(workloads.check(any(),anyString(),anyString(),anyString(),anyInt())).thenReturn(new OkeWorkloadHealth.Status("미설정","","",0,0,0,Instant.now().toString(),"",List.of()));
            return workloads;
        }
        @Bean @Primary DeploymentOperations previewDeployments() {
            var operations=mock(DeploymentOperations.class);
            var success=new DeploymentRuns.Run("preview-success","주문 API · 2026-11-30 14:00","SUCCEEDED","샘플 결과 · OCI 실행 완료 및 이미지 확인",List.of(new DeploymentRuns.Step("Deploy","orders-api","이미지 적용","SUCCEEDED")));
            var failed=new DeploymentRuns.Run("preview-failed","주문 API · 2026-11-30 13:40","FAILED","샘플 결과 · 배포 단계 실패");
            when(operations.pipelines(any())).thenReturn(List.of(new DeploymentRuns.Pipeline("preview-pipeline","주문 API · 검증 환경","ACTIVE")));
            when(operations.history(any(),anyString(),anyString())).thenReturn(new DeploymentRuns.History(List.of(success,failed),""));
            when(operations.status(any(),anyString(),anyString())).thenAnswer(i->i.getArgument(2).equals("preview-failed")?failed:success);
            when(operations.logs(any(),anyString(),anyString(),anyString(),anyString())).thenReturn(new BuildLogs.Page("READY","샘플 로그",List.of(
                new BuildLogs.Line("2026-11-30T05:00:00.123456789Z","Deploy","Artifact snapshot: {\"name\":\"한글 검증\",\"id\":900719925474099312345,\"same\":1,\"same\":2,\"items\":[null,false,0,\"\"],\"escaped\":\"quote\\\" braces{}\",\"html\":\"<img src=x onerror=alert(1)>\"}"),
                new BuildLogs.Line("2026-11-30T05:00:01Z","Deploy","Partial snapshot: {\"key\":\"provider cut"),
                new BuildLogs.Line("2026-11-30T05:00:02Z","Deploy","UI preview — no deployment executed")),"",""));
            when(operations.prepare(any(),any())).thenAnswer(i->{
                var target=(DeploymentOperations.Target)i.getArgument(1);
                var plan=new DeploymentRuns.Plan(target.pipeline(),"주문 API","검증 환경",List.of("preview-instance"),"preview");
                var assessment=new DeploymentOperations.Assessment(target,Instant.now(),plan,null,List.of(),List.of(),null,List.of());
                return new DeploymentOperations.Prepared("",Instant.now().plusSeconds(300),assessment);
            });
            return operations;
        }
        @Bean @Primary CloudConnection previewConnection() {
            var cloud = mock(CloudConnection.class);
            when(cloud.profiles()).thenReturn(List.of("UI-PREVIEW"));
            when(cloud.connect("UI-PREVIEW")).thenReturn(CONNECTION);
            return cloud;
        }
        @Bean @Primary BuildHistory previewBuilds() {
            var builds = mock(BuildHistory.class);
            when(builds.pipelines(any(), anyString(), anyString())).thenReturn(List.of(new BuildHistory.Pipeline("preview-pipeline", "주문 API", "ACTIVE")));
            when(builds.runs(any(), anyString(), anyString(), anyString())).thenReturn(List.of(
                new BuildHistory.Run("preview-build","orders-arm64-3","FAILED","2026-11-30T05:00:00.123456789Z"),
                new BuildHistory.Run("preview-build-2","orders-arm64-2","SUCCEEDED","2026-11-29T05:00:00Z"),
                new BuildHistory.Run("preview-build-1","orders-arm64-1","FAILED","2026-11-28T05:00:00Z")));
            when(builds.detail(any(),anyString(),anyString(),anyString(),anyString())).thenReturn(new BuildHistory.Detail("preview-build","orders-arm64-3","FAILED","샘플 · 테스트 명령 종료 코드 1",List.of(new BuildHistory.Step("Build and test","FAILED","BUILD"))));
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
            when(registry.credentials(any(), anyString(), anyString())).thenReturn(List.of(new AgentConnectionRegistry.Credential("preview-reference","검토용 인증 참조","not-a-token-file",CONNECTION.profile(),CONNECTION.tenancy(),CONNECTION.user(),"ap-seoul-1","preview-tenancy")));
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
