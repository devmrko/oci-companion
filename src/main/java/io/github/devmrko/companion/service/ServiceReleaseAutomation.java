package io.github.devmrko.companion.service;

import io.github.devmrko.companion.adapter.ServiceReleaseStore;
import io.github.devmrko.companion.domain.ServiceReleases.*;
import io.github.devmrko.companion.port.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class ServiceReleaseAutomation {
    private static final Set<String> ACTIVE = Set.of("CHECKING", "WAITING_CHECKS", "WAITING_SOURCE", "BUILD_SUBMITTING", "BUILDING", "DEPLOY_SUBMITTING", "DEPLOYING");
    private final ServiceReleaseStore store;
    private final ServiceReleaseCatalog github;
    private final OperatingServices services;
    private final CloudConnection cloud;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public ServiceReleaseAutomation(ServiceReleaseStore store, ServiceReleaseCatalog github, OperatingServices services, CloudConnection cloud) {
        this(store, github, services, cloud, Clock.systemUTC());
    }
    ServiceReleaseAutomation(ServiceReleaseStore store, ServiceReleaseCatalog github, OperatingServices services, CloudConnection cloud, Clock clock) {
        this.store = store; this.github = github; this.services = services; this.cloud = cloud; this.clock = clock;
    }
    private Scope scope(DeploymentOperations.Context context) {
        if (context.connection().demo()) throw Errors.SCOPE.exception();
        return new Scope(context.connection(), context.region(), context.compartment());
    }
    public Optional<Snapshot> view(DeploymentOperations.Context context, String service) {
        services.get(context, service);
        return store.read(ServiceReleaseStore.identity(scope(context), service));
    }
    private static List<String> names(String text) {
        if (text == null || text.length() > 1000) throw Errors.INVALID.exception();
        var names = Arrays.stream(text.split(",", -1)).map(String::strip).distinct().toList();
        if (names.isEmpty() || names.size() > 10 || names.stream().anyMatch(n -> n.isBlank() || n.length() > 100 || n.contains("\n") || n.contains("\r"))) throw new IllegalArgumentException("필수 검사 이름을 쉼표로 구분해 1~10개 입력하세요.");
        return names;
    }
    public Snapshot configure(DeploymentOperations.Context context, String service, String repository, boolean prereleases, String requiredChecks, boolean enabled, boolean confirmed) {
        var owner = scope(context); String id = ServiceReleaseStore.identity(owner, service);
        if (enabled && !confirmed) throw Errors.SCOPE.exception();
        return store.locked(id, () -> {
            var entry = services.get(context, service); String repo = github.repository(repository); var checks = names(requiredChecks);
            var old = store.read(id);
            if (old.isPresent() && !old.get().attempts().isEmpty() && ACTIVE.contains(old.get().attempts().getFirst().state())) throw new IllegalStateException("진행 중인 자동 배포가 있습니다. 일시 정지·원본 실행 확인 후 다시 설정하세요.");
            if (old.isEmpty() && store.identities().size() >= 100) throw new IllegalStateException("자동 배포 서비스는 최대 100개입니다.");
            var published = eligible(github.published(repo), prereleases);
            String baseline = published.stream().max(Comparator.comparing(p -> ReleaseVersion.parse(p.tag()).orElseThrow())).map(Published::tag).orElse("");
            var settings = new Settings(owner, service, entry.revision(), repo, enabled, prereleases, checks, baseline, clock.instant());
            var result = new Snapshot(id, settings, old.map(Snapshot::attempts).orElse(List.of()), clock.instant(), "현재 게시된 릴리스는 기준점입니다. 활성화 후 더 높은 새 버전부터 확인합니다.");
            store.save(result); return result;
        });
    }
    public Snapshot enabled(DeploymentOperations.Context context, String service, boolean enabled, boolean confirmed) {
        String id = ServiceReleaseStore.identity(scope(context), service);
        if (enabled && !confirmed) throw Errors.SCOPE.exception();
        return store.locked(id, () -> {
            var data = view(context, service).orElseThrow(Errors.MISSING::exception); var s = data.settings();
            if (enabled && (!services.get(context, service).revision().equals(s.serviceRevision()) || !data.attempts().isEmpty() && Set.of("UNKNOWN", "BLOCKED").contains(data.attempts().getFirst().state()))) throw new IllegalStateException("설정 변경 또는 미확인 실행이 있습니다. 원본 이력을 확인하고 설정을 다시 저장하세요.");
            var settings = new Settings(s.scope(), s.service(), s.serviceRevision(), s.repository(), enabled, s.prereleases(), s.requiredChecks(), s.baseline(), s.enabledAt());
            var result = new Snapshot(id, settings, data.attempts(), data.checkedAt(), enabled ? "자동 배포 활성화" : "자동 배포 일시 정지 · 시작한 클라우드 작업은 취소하지 않습니다.");
            store.save(result); return result;
        });
    }
    public void poll(DeploymentOperations.Context context, String service) {
        String id = ServiceReleaseStore.identity(scope(context), service); services.get(context, service);
        store.locked(id, () -> { tick(id); return null; });
    }
    public void pollAll() {
        for (String id : store.identities()) {
            try { store.locked(id, () -> { tick(id); return null; }); }
            catch (RuntimeException ignored) { /* A busy or invalid service must not prevent other services from progressing. */ }
        }
    }
    private List<Published> eligible(List<Published> releases, boolean prereleases) {
        return releases.stream().filter(p -> ReleaseVersion.parse(p.tag()).filter(v -> prereleases || !p.prerelease() && v.pre().isEmpty()).isPresent()).toList();
    }
    private DeploymentOperations.Context context(Snapshot data) {
        var s = data.settings(); var expected = s.scope().connection(); var actual = cloud.connect(expected.profile());
        if (actual.demo() || !actual.profile().equals(expected.profile()) || !actual.tenancy().equals(expected.tenancy()) || !actual.user().equals(expected.user())) throw Errors.SCOPE.exception();
        return new DeploymentOperations.Context(actual, s.scope().region(), s.scope().compartment(), "service-release-" + data.id());
    }
    private void tick(String id) {
        var data = store.read(id).orElseThrow(Errors.MISSING::exception); if (!data.settings().enabled()) return;
        Attempt attempt = data.attempts().isEmpty() ? null : data.attempts().getFirst();
        try {
            var c = context(data); var s = data.settings();
            if (!services.get(c, s.service()).revision().equals(s.serviceRevision()) || s.requiredChecks().isEmpty()) {
                stop(data, attempt, "BLOCKED", "서비스 설정이 변경됐습니다. 대상을 다시 확인해 자동 배포를 설정하세요."); return;
            }
            if (attempt != null && Set.of("BUILD_SUBMITTING", "DEPLOY_SUBMITTING").contains(attempt.state())) {
                stop(data, attempt, "UNKNOWN", "요청 도중 중단됐습니다. 원본 빌드·배포 이력을 확인하세요. 자동 재요청하지 않습니다."); return;
            }
            if (attempt != null && ACTIVE.contains(attempt.state())) {
                if (attempt.startedAt().plus(Duration.ofHours(24)).isBefore(clock.instant())) { stop(data, attempt, "UNKNOWN", "24시간 내 완료를 확인하지 못했습니다. 원본 실행을 확인하세요."); return; }
                advance(data, attempt, c); return;
            }
            var seen = new ArrayList<String>(); seen.add(s.baseline()); data.attempts().stream().filter(a -> a.release().url().startsWith(s.repository() + "/releases/")).forEach(a -> seen.add(a.release().tag()));
            var highest = seen.stream().flatMap(t -> ReleaseVersion.parse(t).stream()).max(Comparator.naturalOrder());
            var candidate = eligible(github.published(s.repository()), s.prereleases()).stream()
                    .filter(p -> p.publishedAt().isAfter(s.enabledAt()))
                    .filter(p -> !p.publishedAt().isAfter(clock.instant()))
                    .filter(p -> highest.isEmpty() || ReleaseVersion.parse(p.tag()).orElseThrow().compareTo(highest.get()) > 0)
                    .max(Comparator.comparing(p -> ReleaseVersion.parse(p.tag()).orElseThrow()));
            if (candidate.isEmpty()) { save(data, null, "새 릴리스 없음", false); return; }
            attempt = new Attempt(UUID.randomUUID().toString(), candidate.get(), "", "CHECKING", "", List.of(), "", "새 릴리스 감지", clock.instant(), clock.instant());
            save(data, attempt, "", false); // Detection is durable before any operation is considered.
        } catch (io.github.devmrko.companion.error.BusinessException e) {
            if (Set.of("MISSING", "SCOPE").contains(e.code())) stop(data, attempt, "BLOCKED", e.getMessage());
            else save(data, null, e.getMessage(), false);
        } catch (RuntimeException e) { save(data, null, PipelineIamRules.safe(e.getMessage()), false); }
    }
    private List<Check> report(Settings settings, String commit) {
        var all = github.checks(settings.repository(), commit); var result = new ArrayList<Check>();
        for (String name : settings.requiredChecks()) result.add(all.stream().filter(c -> c.name().equals(name) && c.commit().equals(commit) && c.provider().equals("github-actions"))
                .max(Comparator.comparingLong(Check::id)).orElse(new Check(0, name, commit, "github-actions", "missing", "", "검사 결과 없음", "")));
        return List.copyOf(result);
    }
    private Attempt change(Attempt a, String commit, String state, String operation, List<Check> checks, String digest, String message) {
        return new Attempt(a.id(), a.release(), commit, state, operation, checks, digest, message, a.startedAt(), clock.instant());
    }
    private boolean publishedAndPinned(Settings s, Attempt a) {
        return eligible(github.published(s.repository()), s.prereleases()).stream().anyMatch(p -> p.id() == a.release().id() && p.tag().equals(a.release().tag()))
                && github.commit(s.repository(), a.release().tag()).equals(a.commit());
    }
    private void advance(Snapshot data, Attempt a, DeploymentOperations.Context c) {
        var s = data.settings();
        if (a.state().equals("DEPLOYING")) {
            var status = services.status(c, a.operation()); var deploy = status.deployment();
            if (status.release().state().equals("UNKNOWN") || deploy == null) { stop(data, a, "UNKNOWN", "배포 실행을 확인할 수 없습니다. 원본 이력을 확인하세요."); return; }
            String state = deploy.state().equals("SUCCEEDED") ? "VERIFIED" : Set.of("FAILED", "CANCELED").contains(deploy.state()) ? "FAILED" : "DEPLOYING";
            save(data, change(a, a.commit(), state, a.operation(), a.checks(), status.build().digest(), state.equals("VERIFIED") ? "빌드 digest·Pod Ready 확인 · 업무 검증은 별도" : deploy.detail()), "", false); return;
        }
        if (a.state().equals("BUILDING")) {
            var status = services.status(c, a.operation());
            if (status.build().state().equals("RUNNING")) { save(data, null, "빌드 진행 중 · " + status.build().phase(), false); return; }
            if (!status.build().state().equals("SUCCEEDED")) { stop(data, a, status.build().state().equals("UNKNOWN") ? "UNKNOWN" : "FAILED", status.build().error()); return; }
        }
        String commit = github.commit(s.repository(), a.release().tag());
        if (!a.commit().isEmpty() && !a.commit().equals(commit)) { stop(data, a, "BLOCKED", "게시된 태그의 커밋이 변경됐습니다. 자동 배포를 중단합니다."); return; }
        a = change(a, commit, a.state(), a.operation(), report(s, commit), a.digest(), "");
        if (!publishedAndPinned(s, a)) { stop(data, a, "BLOCKED", "릴리스 게시 상태 또는 태그 커밋이 변경됐습니다."); return; }
        if (a.checks().stream().anyMatch(check -> !check.status().equals("completed") || !check.conclusion().equals("success"))) {
            save(data, change(a, commit, a.operation().isBlank() ? "WAITING_CHECKS" : "BUILDING", a.operation(), a.checks(), a.digest(), "필수 검사 미통과 · 보고서 확인 필요"), "", false); return;
        }
        if (a.operation().isBlank()) {
            OperatingServices.BuildPlan plan;
            try { plan = services.prepareReleaseBuild(c, s.service(), a.release().tag(), commit); }
            catch (RuntimeException e) { save(data, change(a, commit, "WAITING_SOURCE", "", a.checks(), "", PipelineIamRules.safe(e.getMessage())), "", false); return; }
            if (!plan.service().revision().equals(s.serviceRevision())) { stop(data, a, "BLOCKED", "빌드 준비 중 서비스 설정이 변경됐습니다."); return; }
            var claimed = change(a, commit, "BUILD_SUBMITTING", "", a.checks(), "", "빌드 요청 확인 중"); save(data, claimed, "", false);
            try { var run = services.build(c, plan); save(data, change(a, commit, "BUILDING", run.id(), a.checks(), "", "빌드 접수"), "", false); }
            catch (RuntimeException e) { stop(data, claimed, "UNKNOWN", PipelineIamRules.safe(e.getMessage())); }
        } else {
            var plan = services.prepareDeploy(c, a.operation());
            if (!plan.release().service().revision().equals(s.serviceRevision())) { stop(data, a, "BLOCKED", "배포 준비 중 서비스 설정이 변경됐습니다."); return; }
            var claimed = change(a, commit, "DEPLOY_SUBMITTING", a.operation(), a.checks(), a.digest(), "배포 요청 확인 중"); save(data, claimed, "", false);
            try { services.deploy(c, plan); save(data, change(a, commit, "DEPLOYING", a.operation(), a.checks(), a.digest(), "배포 접수"), "", false); }
            catch (RuntimeException e) { stop(data, claimed, "UNKNOWN", PipelineIamRules.safe(e.getMessage())); }
        }
    }
    private void stop(Snapshot data, Attempt attempt, String state, String message) {
        boolean disable = Set.of("BLOCKED", "UNKNOWN").contains(state);
        save(data, attempt == null ? null : change(attempt, attempt.commit(), state, attempt.operation(), attempt.checks(), attempt.digest(), PipelineIamRules.safe(message)), message, disable);
    }
    private void save(Snapshot old, Attempt attempt, String notice, boolean disable) {
        // Always reread: a previous durable operation claim must never be overwritten after an error.
        var current = store.read(old.id()).orElse(old); var attempts = new ArrayList<>(current.attempts());
        if (attempt != null) { attempts.removeIf(a -> a.id().equals(attempt.id())); attempts.add(0, attempt); }
        var s = current.settings();
        if (disable) s = new Settings(s.scope(), s.service(), s.serviceRevision(), s.repository(), false, s.prereleases(), s.requiredChecks(), s.baseline(), s.enabledAt());
        store.save(new Snapshot(current.id(), s, attempts.stream().limit(20).toList(), clock.instant(), PipelineIamRules.safe(notice)));
    }
}
