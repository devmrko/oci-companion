package io.github.devmrko.companion.web;

import io.github.devmrko.companion.port.DeploymentOperations;
import io.github.devmrko.companion.service.*;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
@Profile("!legacy")
public class ServiceReleasePages {
    private final CatalogPages catalog;
    private final OperatingServices services;
    private final ServiceReleaseAutomation automation;
    public ServiceReleasePages(CatalogPages catalog, OperatingServices services, ServiceReleaseAutomation automation) {
        this.catalog = catalog; this.services = services; this.automation = automation;
    }
    private DeploymentOperations.Context context(Authentication auth, HttpSession session) {
        var c = SecurityConfig.connection(auth); var s = catalog.selection(c, session);
        if (c.demo() || session.getAttribute("scopeInvalid") != null) throw Errors.SCOPE.exception();
        return new DeploymentOperations.Context(c, s.region(), s.compartment(), session.getId());
    }
    private String location(String selected) { return "redirect:" + UriComponentsBuilder.fromPath("/services/releases").queryParam("selected", selected).build().encode().toUriString(); }
    @GetMapping("/services/releases")
    String page(Authentication auth, HttpServletRequest request, Model model, @RequestParam String selected) {
        catalog.navigation(auth, request, model); var c = context(auth, request.getSession());
        model.addAttribute("selectedService", services.get(c, selected));
        var data = automation.view(c, selected); model.addAttribute("automation", data.orElse(null));
        model.addAttribute("settings", data.map(d -> d.settings()).orElse(null));
        model.addAttribute("scopeBack", "/services/releases?selected=" + selected);
        return "service-releases";
    }
    @PostMapping("/services/releases/configure")
    String configure(Authentication auth, HttpSession session, RedirectAttributes flash, @RequestParam String selected,
                     @RequestParam String repository, @RequestParam String requiredChecks,
                     @RequestParam(defaultValue = "false") boolean prereleases, @RequestParam(defaultValue = "false") boolean enabled,
                     @RequestParam(defaultValue = "false") boolean confirmed) {
        automation.configure(context(auth, session), selected, repository, prereleases, requiredChecks, enabled, confirmed);
        flash.addFlashAttribute("message", "릴리스 자동 배포 설정을 저장했습니다.");
        return location(selected);
    }
    @PostMapping("/services/releases/enabled")
    String enabled(Authentication auth, HttpSession session, @RequestParam String selected, @RequestParam boolean enabled,
                   @RequestParam(defaultValue = "false") boolean confirmed) {
        automation.enabled(context(auth, session), selected, enabled, confirmed); return location(selected);
    }
    @PostMapping("/services/releases/poll")
    String poll(Authentication auth, HttpSession session, @RequestParam String selected) {
        automation.poll(context(auth, session), selected); return location(selected);
    }
    @ExceptionHandler({IllegalStateException.class, IllegalArgumentException.class, io.github.devmrko.companion.error.BusinessException.class})
    String error(Exception exception, Model model) {
        model.addAttribute("message", PipelineIamRules.safe(exception.getMessage())); return "operating-service-error";
    }
}
