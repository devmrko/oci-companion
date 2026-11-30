package io.github.devmrko.companion.adapter;

import io.github.devmrko.companion.domain.ServiceReleases.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Explicit automation settings and durable operation receipts, separate from editing drafts. */
@Component
public class ServiceReleaseStore {
    private final Path root;
    private final JsonMapper json = JsonMapper.builder().build();
    public ServiceReleaseStore(@Value("${companion.data-dir}") String directory) { root = Path.of(directory).resolve("service-releases"); }
    public static String identity(Scope scope, String service) {
        try {
            var c = scope.connection();
            String value = String.join("\n", c.profile(), c.tenancy(), c.user(), scope.region(), scope.compartment(), service);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("자동 배포 식별 오류"); }
    }
    private Path path(String id, String suffix) {
        if (id == null || !id.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("자동 배포 식별 오류");
        return root.resolve(id + suffix);
    }
    public List<String> identities() {
        if (!Files.exists(root)) return List.of();
        try (var files = Files.list(root)) {
            var ids = files.map(p -> p.getFileName().toString()).filter(n -> n.matches("[a-f0-9]{64}\\.json")).map(n -> n.substring(0, 64)).limit(101).toList();
            if (ids.size() > 100) throw new IllegalStateException("자동 배포 서비스 100개 제한 초과");
            return ids;
        } catch (java.io.IOException e) { throw new IllegalStateException("자동 배포 목록 읽기 실패"); }
    }
    public Optional<Snapshot> read(String id) {
        var file = path(id, ".json"); if (!Files.exists(file)) return Optional.empty();
        try {
            if (Files.size(file) > 2_000_000) throw new IllegalStateException();
            var data = json.readValue(Files.readAllBytes(file), Snapshot.class);
            if (!id.equals(data.id()) || !id.equals(identity(data.settings().scope(), data.settings().service()))) throw new IllegalStateException();
            return Optional.of(data);
        } catch (Exception e) { throw new IllegalStateException("자동 배포 기록 읽기 실패 · 실행하지 않았습니다."); }
    }
    public void save(Snapshot data) {
        Path temporary = null;
        try {
            Files.createDirectories(root); Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("rwx------"));
            temporary = Files.createTempFile(root, ".release-", ".tmp", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            Files.write(temporary, json.writeValueAsBytes(data));
            Files.move(temporary, path(data.id(), ".json"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { throw new IllegalStateException("자동 배포 기록 저장 실패 · 요청 결과를 원본 이력에서 확인하세요."); }
        finally { if (temporary != null) try { Files.deleteIfExists(temporary); } catch (Exception ignored) {} }
    }
    public <T> T locked(String id, Supplier<T> work) {
        try {
            Files.createDirectories(root); Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("rwx------"));
            try (var channel = FileChannel.open(path(id, ".lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
                Files.setPosixFilePermissions(path(id, ".lock"), PosixFilePermissions.fromString("rw-------"));
                try (var lock = channel.tryLock()) {
                    if (lock == null) throw new IllegalStateException("이 서비스의 자동 배포를 확인 중입니다. 잠시 후 다시 시도하세요.");
                    return work.get();
                }
            }
        } catch (OverlappingFileLockException e) { throw new IllegalStateException("이 서비스의 자동 배포를 확인 중입니다. 잠시 후 다시 시도하세요."); }
        catch (java.io.IOException e) { throw new IllegalStateException("자동 배포 잠금 실패 · 실행하지 않았습니다."); }
    }
}
