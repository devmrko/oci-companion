package io.github.devmrko.companion.preview;

import io.github.devmrko.companion.adapter.*;
import io.github.devmrko.companion.port.*;
import io.github.devmrko.companion.web.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Additional read-only controller/template states missing from the existing fixture suite. */
@SpringBootTest(properties="companion.data-dir=${java.io.tmpdir}/companion-ui-audit-pages")
@ActiveProfiles("demo") @AutoConfigureMockMvc
@Import({OperationsPreview.Fixtures.class, ServiceReleasePreview.Fixtures.class, UiAuditPagesTest.ExtraPages.class})
class UiAuditPagesTest {
    @Autowired MockMvc mvc;
    @MockitoBean ArmBuilds builds;
    @MockitoBean Registry registry;
    @MockitoBean DeploymentEnvironments environments;
    @MockitoBean OciFunctionBuilds functions;
    @MockitoBean RuntimeDiagnostics diagnostics;
    @MockitoBean OkePodLogs logs;
    @MockitoBean OciOkeWorkloadConnections connections;
    @MockitoBean NodePortAccess nodePort;
    @MockitoBean OkeApiAccess apiAccess;
    @MockitoBean DeploymentObservation observation;
    @MockitoBean AgentMonitoring agents;
    @MockitoBean ServiceOnboarding onboarding;
    @MockitoBean SourceServiceOnboarding sourceOnboarding;

    @TestConfiguration static class ExtraPages {
        @Bean ServiceOnboardingPages auditOnboarding(CatalogPages catalog, ServiceOnboarding service) { return new ServiceOnboardingPages(catalog, service); }
        @Bean SourceServiceOnboardingPages auditSourceOnboarding(CatalogPages catalog, ServiceOnboarding service, SourceServiceOnboarding source) { return new SourceServiceOnboardingPages(catalog, service, source); }
    }
    @Test void missingReadOnlyPagesRender() throws Exception {
        var operator = UsernamePasswordAuthenticationToken.authenticated(OperationsPreview.CONNECTION, null, List.of(new SimpleGrantedAuthority("ROLE_OPERATOR")));
        when(observation.read(any(),anyString(),anyString(),anyString(),anyString())).thenReturn(new DeploymentObservation.Context("샘플 배포",List.of(new DeploymentObservation.Target("environment","주문 API","cluster")),List.of("업무 검증은 별도입니다.")));
        when(agents.snapshot(any(),anyString(),anyString())).thenReturn(new AgentMonitoring.Snapshot("주문 API","UP","1.0",List.of(new AgentMonitoring.Trace("sample-request","SUCCEEDED","1.0","sample","sample-model","ap-seoul-1","100","50","150","read","")),"샘플",List.of(new AgentMonitoring.Capability("Trace","CONFIGURED","UNKNOWN")),"샘플"));
        when(diagnostics.inspect(any(),anyString(),anyString(),anyString())).thenReturn(new RuntimeDiagnostics.Snapshot("주문 API", "Java 21", Instant.now(),List.of(new RuntimeDiagnostics.Capability("스레드 덤프","PREPARE","JDK","수집 전")),List.of(new RuntimeDiagnostics.Metric("heap", "used", 12345678, "bytes", Instant.now()))));
        when(logs.choices(any(),anyString(),anyString(),anyString())).thenReturn(new OkePodLogs.Choices("apps", "orders", List.of(new OkePodLogs.Pod("orders-abc", "uid", List.of("app")))));
        when(connections.current(any(),anyString(),anyString(),anyString())).thenReturn(new OkeWorkloadConnections.Settings("", "주문 API", "검증", "", "PUBLIC_ENDPOINT", "apps", "orders", false));
        var routes = List.of("/agents", "/builds/arm", "/agents/connections?view=register", "/agents/connections?selected=preview-app", "/agents/connections/diagnostics?selected=preview-app", "/agents/connections/logs?selected=preview-app", "/agents/connections/oke", "/environments/oke/nodeport", "/environments/oke/access", "/deployments/oke/access", "/deployments/observe?pipeline=preview&run=preview", "/services", "/services?view=register", "/services?selected=orders", "/services?selected=orders&tab=history", "/services?selected=orders&tab=settings", "/services?run="+ServiceReleasePreview.Fixtures.RUN, "/services/new", "/services/new/source", "/services/releases?selected=orders");
        for (String route : routes) {
            var session = new MockHttpSession(); session.setAttribute("scopeLoaded", true);
            mvc.perform(get(route).with(authentication(operator)).session(session)).andExpect(status().isOk());
        }
        var session = new MockHttpSession(); session.setAttribute("scopeLoaded", true);
        when(onboarding.templates(any())).thenThrow(new IllegalArgumentException("샘플 · 서비스 설정을 확인하세요."));
        mvc.perform(get("/services/new").with(authentication(operator)).session(session)).andExpect(status().isOk());
    }
    @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="companion.ui-audit-dir",matches=".+")
    void postOnlyResultHasAnIsolatedVisualFixture() throws Exception {
        var operator = UsernamePasswordAuthenticationToken.authenticated(OperationsPreview.CONNECTION, null, List.of(new SimpleGrantedAuthority("ROLE_OPERATOR")));
        mvc.perform(get("/__ui-audit/trigger").with(authentication(operator))).andExpect(status().isOk()).andExpect(view().name("build-trigger-created"));
    }
}
