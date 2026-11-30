package io.github.devmrko.companion.adapter;

import io.github.devmrko.companion.port.GitCredentials;
import java.io.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class GitHubServiceReleasesTest {
    final String repo="https://github.com/owner/app", sha="a".repeat(40);
    final GitCredentials credentials=mock(GitCredentials.class);
    final HttpClient http=mock(HttpClient.class);
    final Map<String,String> bodies=new HashMap<>();
    final List<HttpRequest> requests=new ArrayList<>();
    GitHubServiceReleases catalog; int code=200;
    @SuppressWarnings("unchecked") @BeforeEach void fixtures() throws Exception {
        catalog=new GitHubServiceReleases(credentials,http);
        when(http.send(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenAnswer(call->{
            HttpRequest request=call.getArgument(0);requests.add(request);
            assertEquals("https",request.uri().getScheme());assertEquals("api.github.com",request.uri().getHost());assertEquals("GET",request.method());
            HttpResponse<InputStream> response=mock(HttpResponse.class);when(response.statusCode()).thenReturn(code);
            when(response.body()).thenReturn(new ByteArrayInputStream(bodies.getOrDefault(request.uri().getRawPath(),"{}").getBytes(StandardCharsets.UTF_8)));return response;
        });
    }
    @Test void repositoryRestrictsDestinationAndCanonicalizesSuffix(){
        assertEquals(repo,catalog.repository(repo+".git/"));
        for(String url:List.of("http://github.com/owner/app","https://github.com.evil/owner/app","https://github.com:443/owner/app","https://token@github.com/owner/app",repo+"?token=x","https://github.com/../app",repo+"/extra"))assertThrows(RuntimeException.class,()->catalog.repository(url));
        verifyNoInteractions(http);
    }
    @Test void draftsAreExcludedAndLinksComeFromValidatedRepository(){
        bodies.put("/repos/owner/app/releases","[{\"id\":1,\"draft\":true},{\"id\":2,\"tag_name\":\"v1.0.0\",\"published_at\":\"2026-11-30T00:00:00Z\",\"draft\":false,\"prerelease\":false,\"html_url\":\"javascript:bad\"}]");
        var result=catalog.published(repo);assertEquals(1,result.size());assertEquals(repo+"/releases/tag/v1.0.0",result.getFirst().url());assertTrue(requests.getFirst().headers().firstValue("Authorization").isEmpty());
    }
    @Test void annotatedTagsPeelToCommitInsteadOfUsingTargetCommitish(){
        String tagged="b".repeat(40);
        bodies.put("/repos/owner/app/git/ref/tags/v1.0.0","{\"object\":{\"sha\":\""+tagged+"\",\"type\":\"tag\"}}");
        bodies.put("/repos/owner/app/git/tags/"+tagged,"{\"object\":{\"sha\":\""+sha+"\",\"type\":\"commit\"}}");
        assertEquals(sha,catalog.commit(repo,"v1.0.0"));assertEquals(2,requests.size());
    }
    @Test void reportsKeepEscapedDisplayTextAndRejectExternalLinks(){
        bodies.put("/repos/owner/app/commits/"+sha+"/check-runs","{\"total_count\":1,\"check_runs\":[{\"id\":1,\"name\":\"security\",\"head_sha\":\""+sha+"\",\"app\":{\"slug\":\"github-actions\"},\"status\":\"completed\",\"conclusion\":\"failure\",\"details_url\":\"https://evil.invalid/report\",\"output\":{\"summary\":\"<script>text</script> token=hidden\"}}]}");
        var check=catalog.checks(repo,sha).getFirst();assertEquals("",check.url());assertTrue(check.summary().contains("<script>"));assertFalse(check.summary().contains("hidden"));assertEquals("failure",check.conclusion());
    }
    @Test void errorsAndOversizedOrIncompleteReportsNeverLookPassing(){
        code=403;assertThrows(RuntimeException.class,()->catalog.published(repo));code=200;
        bodies.put("/repos/owner/app/releases"," ".repeat(2_000_001));assertThrows(RuntimeException.class,()->catalog.published(repo));
        bodies.put("/repos/owner/app/commits/"+sha+"/check-runs","{\"total_count\":101,\"check_runs\":[]}");assertThrows(RuntimeException.class,()->catalog.checks(repo,sha));
    }
    @Test void configuredTokenOnlyGoesToFixedGithubApi(){
        when(credentials.allowedHost("github.com")).thenReturn(true);when(credentials.configured("github.com")).thenReturn(new GitCredentials.Authentication("user","token-value"));
        bodies.put("/repos/owner/app/releases","[]");catalog.published(repo);assertEquals("Bearer token-value",requests.getFirst().headers().firstValue("Authorization").orElseThrow());
    }
}
