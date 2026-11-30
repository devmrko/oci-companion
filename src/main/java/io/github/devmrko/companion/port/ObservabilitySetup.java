package io.github.devmrko.companion.port;

import io.github.devmrko.companion.domain.Models.Connection;
import java.util.List;

/** App-scoped configuration only. Provider UIs own telemetry storage and analysis. */
public interface ObservabilitySetup {
 record Settings(String provider,String dashboard,String endpoint,String service,String runtime,String agentId) {
  public Settings(String provider,String dashboard,String endpoint,String service,String runtime){this(provider,dashboard,endpoint,service,runtime,"");}
 }
 record Provider(String id,String name,String installation,String instrumentation,String note) {}
 record Signal(String name,String readiness,String evidence) {}
 List<Provider> providers();
 Settings get(Connection c,String region,String compartment,String app);
 void save(Connection c,String region,String compartment,String app,Settings settings);
 String instrumentation(Settings settings);
 java.util.Map<String,String> installationFiles(String provider);
 /** Capability/configuration information only; never a claim that telemetry was received. */
 default List<Signal> signals(Settings settings) {
  boolean traceOnly = settings.provider().equals("pinpoint") && !settings.runtime().equals("java-pinpoint");
  return List.of(
   new Signal("요청 추적", "설정 생성 · 수집 미확인", "계측 적용 후 제품에서 서비스명·최근 요청·오류 요청을 확인하세요."),
   new Signal("요청량·오류율·p95/p99", traceOnly ? "현재 OTLP 경로 미지원" : "수집 미확인", traceOnly ? "현재 Pinpoint OTLP 설정은 trace만 보냅니다. 메트릭은 별도 수집 경로가 필요합니다." : "시계열·히스토그램이 실제 수집되어야 합니다. 누적 건수·총 시간을 RPS나 백분위로 해석하지 않습니다."),
   new Signal("로그", traceOnly ? "현재 OTLP 경로 미지원" : "연결·수집 미확인", "Pod/OCI 로그와 APM 로그 수집을 구분합니다. 제품에서 최근 로그와 요청 ID 연결을 확인하세요."),
   new Signal("런타임 진단", settings.runtime().equals("python") ? "지원 도구별 별도 연결" : "지원 경로별 확인 필요", settings.runtime().equals("java-pinpoint") ? "Pinpoint 네이티브 에이전트·실시간 모듈·권한을 확인하세요. 설정만으로 덤프 수집 성공을 보장하지 않습니다." : "Java Actuator 진단과 Python 스택/프로파일 도구는 지원 범위가 다릅니다."),
   new Signal("경보·알림", "규칙·전달 확인 필요", "OCI 경보 상태는 별도 화면에서 조회합니다. 설정 저장이나 알림 주제 존재만으로 실제 수신을 보장하지 않습니다.")
  );
 }
}
