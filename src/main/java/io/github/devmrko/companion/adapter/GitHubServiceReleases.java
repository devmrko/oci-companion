package io.github.devmrko.companion.adapter;

import io.github.devmrko.companion.domain.ServiceReleases.*;
import io.github.devmrko.companion.port.*;
import io.github.devmrko.companion.service.PipelineIamRules;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class GitHubServiceReleases implements ServiceReleaseCatalog {
    private final GitCredentials credentials;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder().build();
    @org.springframework.beans.factory.annotation.Autowired
    public GitHubServiceReleases(GitCredentials credentials) {
        this(credentials, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build());
    }
    GitHubServiceReleases(GitCredentials credentials, HttpClient http) { this.credentials = credentials; this.http = http; }
    public String repository(String url) {
        try {
            var uri = URI.create(url.strip());
            if (!"https".equals(uri.getScheme()) || !"github.com".equalsIgnoreCase(uri.getHost()) || uri.getPort() != -1 || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) throw new IllegalArgumentException();
            String path = uri.getPath().replaceAll("/$", "").replaceAll("\\.git$", "");
            if (!path.matches("/[A-Za-z0-9_-][A-Za-z0-9_.-]{0,99}/[A-Za-z0-9_-][A-Za-z0-9_.-]{0,99}")) throw new IllegalArgumentException();
            return "https://github.com" + path;
        } catch (Exception e) { throw new IllegalArgumentException("GitHub 저장소의 HTTPS 주소를 입력하세요."); }
    }
    private String api(String repository) { return "https://api.github.com/repos" + URI.create(repository(repository)).getPath(); }
    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20"); }
    private JsonNode get(String url) {
        try {
            var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/vnd.github+json").header("User-Agent", "OCI-Companion");
            if (credentials.allowedHost("github.com")) request.header("Authorization", "Bearer " + credentials.configured("github.com").password());
            var response = http.send(request.GET().build(), HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                if (response.statusCode() != 200) throw new IllegalStateException("GitHub 조회 실패 · HTTP " + response.statusCode() + " · 저장소·Contents/Checks 읽기 권한·요청 제한을 확인하세요.");
                byte[] data = body.readNBytes(2_000_001);
                if (data.length > 2_000_000) throw new IllegalStateException("GitHub 응답 크기 제한 초과");
                return json.readTree(data);
            }
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException("GitHub 조회 중단"); }
        catch (IllegalStateException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("GitHub 조회 실패 · 연결·응답 형식을 확인하세요."); }
    }
    public List<Published> published(String repository) {
        var items = get(api(repository) + "/releases?per_page=100");
        if (!items.isArray()) throw new IllegalStateException("GitHub 릴리스 응답 형식 오류");
        var releases = new ArrayList<Published>();
        for (var item : items) {
            if (item.path("draft").asBoolean(true)) continue;
            String tag = item.path("tag_name").asString(""); long id = item.path("id").asLong(0);
            if (id <= 0 || tag.isBlank() || tag.length() > 255) continue;
            try { releases.add(new Published(id, tag, Instant.parse(item.path("published_at").asString()), item.path("prerelease").asBoolean(true), repository(repository) + "/releases/tag/" + encode(tag))); }
            catch (DateTimeException ignored) { /* Unpublished or malformed dates cannot authorize deployment. */ }
        }
        return List.copyOf(releases);
    }
    public String commit(String repository, String tag) {
        if (tag == null || tag.isBlank() || tag.length() > 255) throw new IllegalArgumentException("릴리스 태그 오류");
        JsonNode object = get(api(repository) + "/git/ref/tags/" + encode(tag)).path("object");
        for (int depth = 0; depth < 6; depth++) {
            String sha = object.path("sha").asString("");
            if (!sha.matches("[a-f0-9]{40}")) break;
            if (object.path("type").asString("").equals("commit")) return sha;
            if (!object.path("type").asString("").equals("tag")) break;
            object = get(api(repository) + "/git/tags/" + sha).path("object");
        }
        throw new IllegalStateException("릴리스 태그의 커밋을 확인할 수 없습니다.");
    }
    public List<Check> checks(String repository, String commit) {
        if (!commit.matches("[a-f0-9]{40}")) throw new IllegalArgumentException("커밋 오류");
        var result = get(api(repository) + "/commits/" + commit + "/check-runs?filter=latest&per_page=100");
        if (!result.path("check_runs").isArray() || result.path("total_count").asInt(101) > 100) throw new IllegalStateException("검사 목록이 없거나 100건을 초과해 통과 여부를 확인할 수 없습니다.");
        var checks = new ArrayList<Check>();
        for (var item : result.path("check_runs")) {
            String url = item.path("details_url").asString("");
            try { var uri = URI.create(url); if (!url.startsWith(repository(repository) + "/") || !"https".equals(uri.getScheme()) || uri.getUserInfo() != null || uri.getPort() != -1) url = ""; }
            catch (Exception e) { url = ""; }
            String summary = PipelineIamRules.safe(item.path("output").path("summary").asString(""));
            checks.add(new Check(item.path("id").asLong(0), item.path("name").asString(""), item.path("head_sha").asString(""),
                    item.path("app").path("slug").asString(""), item.path("status").asString(""), item.path("conclusion").asString(""),
                    summary.substring(0, Math.min(4000, summary.length())), url));
        }
        return List.copyOf(checks);
    }
}
