package io.github.devmrko.companion.service;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ReleaseVersionTest {
    @Test void semanticPrecedenceAndBuildMetadata() {
        var tags = List.of("1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta", "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0-rc.1", "1.0.0", "1.0.1", "1.10.0", "2.0.0");
        for (int i = 1; i < tags.size(); i++) assertTrue(ReleaseVersion.parse(tags.get(i-1)).orElseThrow().compareTo(ReleaseVersion.parse(tags.get(i)).orElseThrow()) < 0);
        assertEquals(0, ReleaseVersion.parse("v1.0.0+build1").orElseThrow().compareTo(ReleaseVersion.parse("1.0.0+build2").orElseThrow()));
        for (String value : List.of("main", "v01.0.0", "1.0", "1.0.0-alpha.01", "1.0.0-", "../v1.0.0")) assertTrue(ReleaseVersion.parse(value).isEmpty());
    }
}
