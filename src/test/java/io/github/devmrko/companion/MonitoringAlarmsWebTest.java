package io.github.devmrko.companion;

import io.github.devmrko.companion.port.MonitoringAlarms;
import io.github.devmrko.companion.service.Errors;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="companion.data-dir=${java.io.tmpdir}/companion-alarms-web")
@ActiveProfiles("demo") @AutoConfigureMockMvc
class MonitoringAlarmsWebTest {
    @Autowired MockMvc mvc;
    @MockitoBean MonitoringAlarms alarms;
    MockHttpSession session() throws Exception {
        return (MockHttpSession) mvc.perform(post("/connect").with(csrf()).param("profile", "DEMO"))
            .andReturn().getRequest().getSession(false);
    }
    @Test void listDrillsDownAndEscapesContentWithPageScopedCounts() throws Exception {
        var row = new MonitoringAlarms.Evaluation("ocid1.alarm.oc1..test", "API <script>alert(1)</script>", "CRITICAL", "FIRING",
            Instant.parse("2026-11-30T01:00:00Z"), new MonitoringAlarms.Suppression("ACTIVE", null, null));
        when(alarms.list(any(), anyString(), anyString(), eq("FIRING"), eq("")))
            .thenReturn(new MonitoringAlarms.Snapshot(Instant.parse("2026-11-30T01:01:00Z"), List.of(row), "next-token"));
        mvc.perform(get("/monitoring/alarms").session(session()).param("state", "FIRING"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("현재 페이지에 한합니다")))
            .andExpect(content().string(containsString("next-token"))).andExpect(content().string(containsString("알림 억제 중")))
            .andExpect(content().string(containsString("API &lt;script&gt;")))
            .andExpect(content().string(not(containsString("API <script>"))))
            .andExpect(content().string(containsString("/monitoring/alarms/ocid1.alarm.oc1..test")));
    }
    @Test void readFailureIsNotRenderedAsZeroAndInvalidScopeMakesNoCall() throws Exception {
        var session = session();
        when(alarms.list(any(), anyString(), anyString(), anyString(), anyString())).thenThrow(Errors.MONITORING_READ.exception());
        mvc.perform(get("/monitoring/alarms").session(session)).andExpect(status().isOk())
            .andExpect(content().string(containsString("조회 실패 · 상태 미확인")))
            .andExpect(content().string(not(containsString("현재 페이지 요약"))));
        clearInvocations(alarms); session.setAttribute("scopeInvalid", true);
        mvc.perform(get("/monitoring/alarms").session(session)).andExpect(status().isOk()); verifyNoInteractions(alarms);
    }
    @Test void emptyIsExplicitAndAnonymousCannotObserveAlarms() throws Exception {
        when(alarms.list(any(), anyString(), anyString(), anyString(), anyString()))
            .thenReturn(new MonitoringAlarms.Snapshot(Instant.now(), List.of(), ""));
        mvc.perform(get("/monitoring/alarms").session(session())).andExpect(status().isOk())
            .andExpect(content().string(containsString("표시할 경보 평가가 없습니다")))
            .andExpect(content().string(containsString("정상이라는 뜻은 아닙니다")));
        clearInvocations(alarms);
        mvc.perform(get("/monitoring/alarms")).andExpect(status().is3xxRedirection()); verifyNoInteractions(alarms);
    }
    @Test void foreignAlarmCannotExposeRuleDetails() throws Exception {
        when(alarms.inspect(any(), anyString(), anyString(), anyString())).thenThrow(Errors.SCOPE.exception());
        mvc.perform(get("/monitoring/alarms/ocid1.alarm.oc1..foreign").session(session())).andExpect(status().isOk())
            .andExpect(content().string(containsString("현재 범위에서 미확인")))
            .andExpect(content().string(not(containsString("OCI에서 경보 열기"))));
    }
    @Test void detailPreservesFiringWhileShowingSuppressionAndDeliveryLimits() throws Exception {
        var observed=Instant.parse("2026-11-30T01:01:00Z");
        var evaluation=new MonitoringAlarms.Evaluation("alarm", "API", "CRITICAL", "FIRING", observed,
            new MonitoringAlarms.Suppression("ACTIVE", observed, observed.plusSeconds(600)));
        when(alarms.inspect(any(), anyString(), anyString(), eq("alarm"))).thenReturn(new MonitoringAlarms.Rule(
            observed,"alarm","API","ACTIVE","ENABLED","orders","Errors[1m].mean() > 1","metrics-comp",false,
            "PT5M","PT30M",List.of("topic-reference"),evaluation,""));
        mvc.perform(get("/monitoring/alarms/alarm").session(session())).andExpect(status().isOk())
            .andExpect(content().string(containsString("발생 · FIRING")))
            .andExpect(content().string(containsString("알림 억제 중")))
            .andExpect(content().string(containsString("Errors[1m].mean() &gt; 1")))
            .andExpect(content().string(containsString("topic-reference")))
            .andExpect(content().string(containsString("수신 성공은 검증하지 않습니다")));
    }
}
