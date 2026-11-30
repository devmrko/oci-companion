package io.github.devmrko.companion.web;

import io.github.devmrko.companion.error.BusinessException;
import io.github.devmrko.companion.port.MonitoringAlarms;
import io.github.devmrko.companion.service.Errors;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller @Profile("!legacy")
public class MonitoringAlarmPages {
    private final CatalogPages catalog;
    private final MonitoringAlarms alarms;
    public MonitoringAlarmPages(CatalogPages catalog, MonitoringAlarms alarms) { this.catalog = catalog; this.alarms = alarms; }

    @GetMapping("/monitoring/alarms") String list(Authentication auth, HttpServletRequest request, Model model,
        @RequestParam(defaultValue = "ALL") String state, @RequestParam(defaultValue = "") String page, @RequestParam(defaultValue = "false") boolean refresh) {
        catalog.navigation(auth, request, model);
        model.addAttribute("scopeBack", "/monitoring/alarms"); model.addAttribute("filter", state); model.addAttribute("refresh", refresh);
        try {
            if (request.getSession().getAttribute("scopeInvalid") != null) throw Errors.SCOPE.exception();
            var c = SecurityConfig.connection(auth); var s = catalog.selection(c, request.getSession());
            model.addAttribute("snapshot", alarms.list(c, s.region(), s.compartment(), state, page));
        } catch (BusinessException | IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("alarmError", "경보 상태를 조회하지 못했습니다. 연결·선택 범위·Monitoring 읽기 권한을 확인하세요.");
        }
        return "monitoring-alarms";
    }
    @GetMapping("/monitoring/alarms/{id}") String detail(Authentication auth, HttpServletRequest request, Model model,
        @PathVariable String id) {
        catalog.navigation(auth, request, model);
        model.addAttribute("scopeBack", "/monitoring/alarms");
        try {
            if (request.getSession().getAttribute("scopeInvalid") != null) throw Errors.SCOPE.exception();
            var c = SecurityConfig.connection(auth); var s = catalog.selection(c, request.getSession());
            model.addAttribute("rule", alarms.inspect(c, s.region(), s.compartment(), id));
            model.addAttribute("nativeAlarmUrl", "https://cloud.oracle.com/monitoring/alarms/"
                + URLEncoder.encode(id, StandardCharsets.UTF_8) + "?region=" + URLEncoder.encode(s.region(), StandardCharsets.UTF_8));
        } catch (BusinessException | IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("alarmError", "경보를 현재 구획에서 확인하지 못했습니다. 목록·선택 범위·읽기 권한을 다시 확인하세요.");
        }
        return "monitoring-alarm-detail";
    }
}
