package io.github.devmrko.companion.adapter;

import com.oracle.bmc.ClientConfiguration;
import com.oracle.bmc.monitoring.MonitoringClient;
import com.oracle.bmc.monitoring.model.AlarmStatusSummary;
import com.oracle.bmc.monitoring.requests.GetAlarmRequest;
import com.oracle.bmc.monitoring.requests.ListAlarmsStatusRequest;
import com.oracle.bmc.retrier.RetryConfiguration;
import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.error.BusinessException;
import io.github.devmrko.companion.port.MonitoringAlarms;
import io.github.devmrko.companion.service.Errors;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OciMonitoringAlarms implements MonitoringAlarms {
    private final String config;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public OciMonitoringAlarms(@Value("${companion.oci-config}") String config) {
        this(config, Clock.systemUTC());
    }
    OciMonitoringAlarms(String config, Clock clock) { this.config = config; this.clock = clock; }

    MonitoringClient client(Connection c, String region) throws java.io.IOException {
        var auth = OciProfiles.load(config, c.profile());
        if (!Objects.equals(auth.getTenantId(), c.tenancy()) || !Objects.equals(auth.getUserId(), c.user()))
            throw Errors.SCOPE.exception();
        var client = MonitoringClient.builder().configuration(ClientConfiguration.builder()
            .connectionTimeoutMillis(3000).readTimeoutMillis(10000)
            .retryConfiguration(RetryConfiguration.NO_RETRY_CONFIGURATION).build()).build(auth);
        client.setRegion(region);
        return client;
    }

    private static void context(Connection c, String region, String compartment) {
        if (c == null || c.demo() || region == null || !region.matches("[a-z][a-z0-9-]{1,63}")
            || compartment == null || compartment.isBlank() || compartment.length() > 512)
            throw Errors.SCOPE.exception();
    }

    @Override public Snapshot list(Connection c, String region, String compartment, String state, String page) {
        context(c, region, compartment);
        if (!Set.of("ALL", "FIRING", "OK").contains(Objects.toString(state, ""))
            || page == null || page.length() > 4096 || page.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("경보 상태와 페이지를 다시 선택하세요.");
        try (var client = client(c, region)) {
            var response = client.listAlarmsStatus(ListAlarmsStatusRequest.builder()
                .compartmentId(compartment).compartmentIdInSubtree(false).limit(50)
                .sortBy(ListAlarmsStatusRequest.SortBy.DisplayName)
                .sortOrder(ListAlarmsStatusRequest.SortOrder.Asc)
                .status(state.equals("ALL") ? null : ListAlarmsStatusRequest.Status.create(state))
                .page(page.isBlank() ? null : page).build());
            var now = clock.instant();
            var rows = response.getItems() == null ? List.<AlarmStatusSummary>of() : response.getItems();
            if (rows.size() > 50) throw new IllegalStateException("Native response exceeds requested page");
            return new Snapshot(now, rows.stream().map(a -> evaluation(a, now)).toList(),
                                Objects.toString(response.getOpcNextPage(), ""));
        } catch (BusinessException e) { throw e; }
        catch (Exception e) { throw Errors.MONITORING_READ.exception(); }
    }

    @Override public Rule inspect(Connection c, String region, String compartment, String id) {
        context(c, region, compartment);
        if (id == null || !id.matches("ocid1\\.alarm\\.[A-Za-z0-9._-]{1,480}"))
            throw new IllegalArgumentException("경보를 목록에서 다시 선택하세요.");
        try (var client = client(c, region)) {
            var alarm = client.getAlarm(GetAlarmRequest.builder().alarmId(id).build()).getAlarm();
            if (alarm == null || !id.equals(alarm.getId()) || !compartment.equals(alarm.getCompartmentId()))
                throw Errors.SCOPE.exception();
            var now = clock.instant();
            Evaluation observed = new Evaluation(id, value(alarm.getDisplayName()), value(alarm.getSeverity()),
                "UNKNOWN", null, suppression(alarm.getSuppression(), now));
            String notice = "평가 상태를 확인하지 못했습니다.";
            if (Boolean.FALSE.equals(alarm.getIsEnabled())) {
                observed = new Evaluation(id, value(alarm.getDisplayName()), value(alarm.getSeverity()),
                    "DISABLED", null, suppression(alarm.getSuppression(), now));
                notice = "경보 규칙이 비활성 상태입니다. 서비스 정상 여부를 뜻하지 않습니다.";
            } else {
                try {
                    var response = client.listAlarmsStatus(ListAlarmsStatusRequest.builder()
                        .compartmentId(compartment).compartmentIdInSubtree(false)
                        .displayName(alarm.getDisplayName()).limit(100).build());
                    var rows = response.getItems() == null ? List.<AlarmStatusSummary>of() : response.getItems();
                    var match = rows.stream().filter(a -> id.equals(a.getId())).findFirst();
                    if (match.isPresent()) {
                        observed = evaluation(match.get(), clock.instant());
                        notice = "OCI가 보고한 경보 평가 상태입니다. 서비스 전체의 정상·장애 판정은 아닙니다.";
                    } else notice = "평가 상태 미확인 · 동일 이름 조회는 최대 100건입니다. OCI 원본에서 확인하세요.";
                } catch (Exception e) { notice = "규칙은 조회했지만 평가 상태 조회에 실패했습니다. IAM 권한·OCI 상태를 확인하세요."; }
            }
            return new Rule(clock.instant(), id, value(alarm.getDisplayName()), value(alarm.getLifecycleState()),
                alarm.getIsEnabled() == null ? "UNKNOWN" : alarm.getIsEnabled() ? "ENABLED" : "DISABLED",
                value(alarm.getNamespace()), value(alarm.getQuery()), value(alarm.getMetricCompartmentId()),
                Boolean.TRUE.equals(alarm.getMetricCompartmentIdInSubtree()), value(alarm.getPendingDuration()),
                value(alarm.getRepeatNotificationDuration()), alarm.getDestinations() == null ? List.of() : alarm.getDestinations(),
                observed, notice);
        } catch (BusinessException e) { throw e; }
        catch (Exception e) { throw Errors.MONITORING_READ.exception(); }
    }

    private static String value(Object value) {
        if (value == null) return "UNKNOWN";
        if (value instanceof com.oracle.bmc.http.internal.BmcEnum nativeEnum) return nativeEnum.getValue();
        return value.toString();
    }
    private static Instant instant(Date value) { return value == null ? null : value.toInstant(); }
    private static Evaluation evaluation(AlarmStatusSummary a, Instant now) {
        return new Evaluation(value(a.getId()), value(a.getDisplayName()), value(a.getSeverity()),
                              value(a.getStatus()), instant(a.getTimestampTriggered()), suppression(a.getSuppression(), now));
    }
    static Suppression suppression(com.oracle.bmc.monitoring.model.Suppression s, Instant now) {
        if (s == null) return new Suppression("NONE", null, null);
        var from = instant(s.getTimeSuppressFrom()); var until = instant(s.getTimeSuppressUntil());
        if (from == null || until == null || until.isBefore(from)) return new Suppression("UNKNOWN", from, until);
        return new Suppression(now.isBefore(from) ? "SCHEDULED" : now.isAfter(until) ? "ENDED" : "ACTIVE", from, until);
    }
}
