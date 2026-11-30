package io.github.devmrko.companion.adapter;

import io.github.devmrko.companion.service.ServiceReleaseAutomation;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;

@Configuration
@EnableScheduling
@Profile("!legacy & !demo & !ui-preview")
public class ServiceReleaseWorker {
    private final ServiceReleaseAutomation automation;
    public ServiceReleaseWorker(ServiceReleaseAutomation automation) { this.automation = automation; }
    @Scheduled(initialDelayString = "${companion.service-releases.poll-ms:60000}", fixedDelayString = "${companion.service-releases.poll-ms:60000}")
    public void poll() { automation.pollAll(); }
}
