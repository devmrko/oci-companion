package io.github.devmrko.companion.adapter;

import com.oracle.bmc.monitoring.MonitoringClient;
import com.oracle.bmc.monitoring.model.*;
import com.oracle.bmc.monitoring.requests.*;
import com.oracle.bmc.monitoring.responses.*;
import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.error.BusinessException;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OciMonitoringAlarmsTest {
    static final Instant NOW = Instant.parse("2026-11-30T01:00:00Z");
    static final String ID = "ocid1.alarm.oc1..current";
    final Connection connection = new Connection("DEFAULT", "tenancy", "user", "ap-seoul-1", "test", false);
    final MonitoringClient client = mock(MonitoringClient.class);
    final OciMonitoringAlarms adapter = spy(new OciMonitoringAlarms("unused", Clock.fixed(NOW, ZoneOffset.UTC)));
    OciMonitoringAlarmsTest() throws Exception { doReturn(client).when(adapter).client(any(), anyString()); }
    AlarmStatusSummary row() {
        return AlarmStatusSummary.builder().id(ID).displayName("API errors").severity(AlarmStatusSummary.Severity.Critical)
            .status(AlarmStatusSummary.Status.Firing).timestampTriggered(Date.from(NOW.minusSeconds(60)))
            .suppression(Suppression.builder().timeSuppressFrom(Date.from(NOW.minusSeconds(30)))
                         .timeSuppressUntil(Date.from(NOW.plusSeconds(30))).build()).build();
    }
    Alarm rule(String compartment, boolean enabled) {
        return Alarm.builder().id(ID).displayName("API errors").compartmentId(compartment).isEnabled(enabled)
            .namespace("service_metrics").query("errors[1m].mean() > 1").destinations(List.of("topic-ref")).build();
    }
    @Test void observesNativeStateAndSuppressionWithoutCallingItServiceHealth() {
        when(client.listAlarmsStatus(any())).thenReturn(ListAlarmsStatusResponse.builder().items(List.of(row())).opcNextPage("next-token").build());
        var result = adapter.list(connection, "ap-seoul-1", "compartment", "FIRING", "cursor");
        assertThat(result.observedAt()).isEqualTo(NOW);
        assertThat(result.firing()).isEqualTo(1); assertThat(result.suppressed()).isEqualTo(1);
        assertThat(result.nextPage()).isEqualTo("next-token");
        assertThat(result.alarms().getFirst().suppression().state()).isEqualTo("ACTIVE");
        var request = ArgumentCaptor.forClass(ListAlarmsStatusRequest.class); verify(client).listAlarmsStatus(request.capture());
        assertThat(request.getValue().getCompartmentId()).isEqualTo("compartment");
        assertThat(request.getValue().getCompartmentIdInSubtree()).isFalse();
        assertThat(request.getValue().getLimit()).isEqualTo(50);
        assertThat(request.getValue().getStatus()).isEqualTo(ListAlarmsStatusRequest.Status.Firing);
        assertThat(request.getValue().getPage()).isEqualTo("cursor");
    }
    @Test void errorsAreNotReturnedAsAnEmptyHealthyListOrRawProviderText() {
        when(client.listAlarmsStatus(any())).thenThrow(new IllegalStateException("private-token-provider-detail"));
        assertThatThrownBy(() -> adapter.list(connection, "ap-seoul-1", "compartment", "ALL", ""))
            .isInstanceOf(BusinessException.class).hasMessageContaining("조회하지 못했습니다")
            .hasMessageNotContaining("private-token-provider-detail");
    }
    @Test void refusesForeignAlarmBeforeAnyAdditionalStatusQuery() {
        when(client.getAlarm(any())).thenReturn(GetAlarmResponse.builder().alarm(rule("foreign-compartment", true)).build());
        assertThatThrownBy(() -> adapter.inspect(connection, "ap-seoul-1", "compartment", ID)).isInstanceOf(BusinessException.class);
        verify(client, never()).listAlarmsStatus(any());
    }
    @Test void partialStatusFailurePreservesRuleAndExplicitUnknown() {
        when(client.getAlarm(any())).thenReturn(GetAlarmResponse.builder().alarm(rule("compartment", true)).build());
        when(client.listAlarmsStatus(any())).thenThrow(new IllegalStateException("private-provider-reason"));
        var result = adapter.inspect(connection, "ap-seoul-1", "compartment", ID);
        assertThat(result.query()).isEqualTo("errors[1m].mean() > 1");
        assertThat(result.evaluation().state()).isEqualTo("UNKNOWN");
        assertThat(result.evaluationNotice()).contains("평가 상태 조회에 실패").doesNotContain("private-provider-reason");
        assertThat(result.destinations()).containsExactly("topic-ref");
    }
    @Test void sameNameCannotBorrowAnotherAlarmsHealthyStateAndDisabledIsNotOk() {
        when(client.getAlarm(any())).thenReturn(GetAlarmResponse.builder().alarm(rule("compartment", true)).build());
        when(client.listAlarmsStatus(any())).thenReturn(ListAlarmsStatusResponse.builder().items(List.of(row().toBuilder()
            .id("ocid1.alarm.oc1..other").status(AlarmStatusSummary.Status.Ok).build())).build());
        assertThat(adapter.inspect(connection, "ap-seoul-1", "compartment", ID).evaluation().state()).isEqualTo("UNKNOWN");
        clearInvocations(client);
        when(client.getAlarm(any())).thenReturn(GetAlarmResponse.builder().alarm(rule("compartment", false)).build());
        assertThat(adapter.inspect(connection, "ap-seoul-1", "compartment", ID).evaluation().state()).isEqualTo("DISABLED");
        verify(client, never()).listAlarmsStatus(any());
    }
    @Test void boundedInputsAndDemoContextDoNotMakeNativeCalls() {
        assertThatThrownBy(() -> adapter.list(connection, "ap-seoul-1", "compartment", "FAKE_OK", "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.list(connection, "ap-seoul-1", "compartment", "ALL", "x".repeat(4097))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.inspect(connection, "ap-seoul-1", "compartment", "../secret")).isInstanceOf(IllegalArgumentException.class);
        var demo = new Connection("DEMO", "t", "u", "ap-seoul-1", "sample", true);
        assertThatThrownBy(() -> adapter.list(demo, "ap-seoul-1", "compartment", "ALL", "")).isInstanceOf(BusinessException.class);
        verifyNoInteractions(client);
    }
    @Test void suppressionDistinguishesFutureExpiredAndMissingTimes() {
        assertThat(OciMonitoringAlarms.suppression(null, NOW).state()).isEqualTo("NONE");
        var window = Suppression.builder().timeSuppressFrom(Date.from(NOW.plusSeconds(1))).timeSuppressUntil(Date.from(NOW.plusSeconds(10))).build();
        assertThat(OciMonitoringAlarms.suppression(window, NOW).state()).isEqualTo("SCHEDULED");
        assertThat(OciMonitoringAlarms.suppression(window, NOW.plusSeconds(11)).state()).isEqualTo("ENDED");
        assertThat(OciMonitoringAlarms.suppression(Suppression.builder().build(), NOW).state()).isEqualTo("UNKNOWN");
    }
}
