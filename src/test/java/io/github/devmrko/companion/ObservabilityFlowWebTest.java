package io.github.devmrko.companion;

import io.github.devmrko.companion.adapter.AgentConnectionRegistry;
import io.github.devmrko.companion.adapter.NativeObservabilitySetup;
import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.port.ObservabilitySetup;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="companion.data-dir=${java.io.tmpdir}/companion-observability-flow")
@ActiveProfiles("demo") @AutoConfigureMockMvc
class ObservabilityFlowWebTest {
    @Autowired MockMvc mvc;
    @MockitoBean AgentConnectionRegistry registry;
    @MockitoBean ObservabilitySetup setup;
    final Connection connection = new Connection("DEMO", "demo-tenancy", "demo-user", "ap-seoul-1", "test", false);
    final AtomicReference<ObservabilitySetup.Settings> saved = new AtomicReference<>();
    final UsernamePasswordAuthenticationToken operator = UsernamePasswordAuthenticationToken.authenticated(
        connection, null, List.of(new SimpleGrantedAuthority("ROLE_OPERATOR")));
    final ObservabilitySetup.Settings settings = new ObservabilitySetup.Settings(
        "signoz", "https://observability.example", "https://collector.example:4318", "orders", "java");
    MockHttpSession session() { var s = new MockHttpSession(); s.setAttribute("scopeLoaded", true); return s; }
    @BeforeEach void prepare() {
        var app = mock(AgentConnectionRegistry.Registration.class);
        when(app.id()).thenReturn("app"); when(app.name()).thenReturn("주문 API");
        when(app.environment()).thenReturn("staging"); when(app.adapter()).thenReturn("spring-actuator-v1");
        when(registry.get(any(), anyString(), anyString(), eq("app"))).thenReturn(app);
        when(setup.providers()).thenReturn(new NativeObservabilitySetup(null).providers());
        when(setup.get(any(), anyString(), anyString(), eq("app"))).thenAnswer(i -> saved.get());
        when(setup.instrumentation(any())).thenAnswer(i -> new NativeObservabilitySetup(null).instrumentation(i.getArgument(0)));
        when(setup.signals(any())).thenCallRealMethod();
        doAnswer(i -> { saved.set(i.getArgument(4)); return null; }).when(setup).save(any(), anyString(), anyString(), eq("app"), any());
    }
    @Test void chooseConfigureSaveVerifyIsOneScopedFlowAndDoesNotClaimCollection() throws Exception {
        var session = session();
        mvc.perform(get("/agents/connections/observability").with(authentication(operator)).session(session).param("selected", "app"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("이 도구로 연결 설정")))
            .andExpect(content().string(not(containsString("name=\"dashboard\""))));
        mvc.perform(get("/agents/connections/observability").with(authentication(operator)).session(session)
            .param("selected", "app").param("provider", "signoz").param("step", "configure"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("name=\"dashboard\"")))
            .andExpect(content().string(containsString("data-dirty-guard")))
            .andExpect(content().string(not(containsString("신호별 확인 범위"))));
        mvc.perform(post("/agents/connections/observability").with(authentication(operator)).session(session)
            .param("selected", "app").param("region", "ap-seoul-1").param("compartment", "demo-tenancy")
            .param("provider", "signoz").param("dashboard", settings.dashboard()).param("endpoint", settings.endpoint())
            .param("service", "orders").param("runtime", "java")).andExpect(status().isForbidden());
        mvc.perform(post("/agents/connections/observability").with(authentication(operator)).with(csrf()).session(session)
            .param("selected", "app").param("region", "ap-seoul-1").param("compartment", "demo-tenancy")
            .param("provider", "signoz").param("dashboard", settings.dashboard()).param("endpoint", settings.endpoint())
            .param("service", "orders").param("runtime", "java"))
            .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/agents/connections/observability?selected=app&provider=signoz&step=verify"));
        mvc.perform(get("/agents/connections/observability").with(authentication(operator)).session(session)
            .param("selected", "app").param("provider", "signoz").param("step", "verify"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("신호별 확인 범위")))
            .andExpect(content().string(containsString("설정 저장됨"))).andExpect(content().string(containsString("수집 미확인")))
            .andExpect(content().string(not(containsString("name=\"dashboard\""))));
    }
    @Test void scopeChangeCannotSaveAndUnconfiguredVerifyReturnsToConfiguration() throws Exception {
        var session = session();
        mvc.perform(get("/agents/connections/observability").with(authentication(operator)).session(session)
            .param("selected", "app").param("provider", "signoz").param("step", "verify"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("name=\"dashboard\"")));
        mvc.perform(post("/agents/connections/observability").with(authentication(operator)).with(csrf()).session(session)
            .param("selected", "app").param("region", "other-region").param("compartment", "demo-tenancy")
            .param("provider", "signoz").param("dashboard", settings.dashboard()).param("endpoint", settings.endpoint())
            .param("service", "orders").param("runtime", "java"))
            .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/agents/connections"))
            .andExpect(flash().attribute("message", containsString("저장하지 않았습니다")));
        verify(setup, never()).save(any(), anyString(), anyString(), anyString(), any());
    }
}
