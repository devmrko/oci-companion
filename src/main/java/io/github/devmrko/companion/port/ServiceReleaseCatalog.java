package io.github.devmrko.companion.port;

import io.github.devmrko.companion.domain.ServiceReleases.*;
import java.util.List;

public interface ServiceReleaseCatalog {
    String repository(String url);
    List<Published> published(String repository);
    String commit(String repository, String tag);
    List<Check> checks(String repository, String commit);
}
