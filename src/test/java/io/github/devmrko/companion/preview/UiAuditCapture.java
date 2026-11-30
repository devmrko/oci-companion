package io.github.devmrko.companion.preview;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.*;

/** Opt-in export of HTML rendered by fixture-backed MockMvc tests. Never shipped in the app. */
@Configuration
@Profile("ui-audit-capture")
public class UiAuditCapture {
    @org.springframework.stereotype.Controller
    @Profile("ui-audit-capture")
    public static class StageFixture {
        @org.springframework.web.bind.annotation.GetMapping("/__ui-audit/trigger")
        String trigger(org.springframework.ui.Model model) {
            model.addAttribute("created", new io.github.devmrko.companion.port.BuildAutomation.Created("sample-trigger", "https://example.invalid/webhook", "sample-only"));
            model.addAttribute("pipeline", "sample-pipeline");
            return "build-trigger-created";
        }
    }
    @Bean MockMvcBuilderCustomizer auditHtml() {
        return builder -> builder.alwaysDo(result -> {
            String destination = System.getProperty("companion.ui-audit-dir", "");
            var view = result.getModelAndView();
            if (destination.isBlank() || view == null || view.getViewName() == null) return;
            String name = view.getViewName();
            String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
            if (!name.matches("[a-z][a-z0-9-]+") || !html.toLowerCase().contains("<!doctype html>")) return;
            String hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(html.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
            var root = Path.of(destination); Files.createDirectories(root);
            String key = name + "--" + hash;
            Files.writeString(root.resolve(key + ".html"), html);
            Files.writeString(root.resolve(key + ".txt"), name + "\n" + result.getRequest().getMethod() + " " + result.getRequest().getRequestURI() + "\nHTTP " + result.getResponse().getStatus());
        });
    }
}
