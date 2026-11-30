# OCI Companion 기능 기준·공백·보강 (2026-11-30)

소스 선택부터 빌드·배포·문제 확인까지 Companion에서 이어지는 경로를 점검한다. GitHub Actions/GitLab CI/CD, Argo CD, OpenTelemetry, Prometheus/Grafana, OCI Monitoring의 공통 기능을 비교한다. 이를 단일 공식 표준이나 모든 조직의 필수 제품 목록으로 표현하지 않는다. 조사 대상은 기능과 사용자 과업이며 OCI·외부 제품에 이미 있는 엔진을 재구현하지 않는다.

판정 대상은 0c658f7 기준 최신 main과 이번 보강이다. 예전 feature/agent-operations 작업폴더의 미커밋 변경은 보존한다. ‘구현’은 코드 경로가 존재한다는 뜻이며 모든 실제 클라우드/언어/배포 대상이 검증됐다는 의미가 아니다.

## 기능 목록과 필요성

40개 기준(CI 10·CD 11·Monitoring 13·UX 6)을 비교했다. 아래의 후속 항목은 완료된 기능이 아니다.

| ID | 영역·기준 기능 | 현재 구현 근거와 한계 | 판단 |
|---|---|---|---|
| CI01 | 소스·브랜치·커밋 선택 | 소스 버전 조회, SHA 연결, 이미지 빌드 이력 | 유지 |
| CI02 | 명세 미리보기·Git 보관 | BuildSpecTemplates/BuildSpecDocument, 원문 명세·환경값 분리 | 유지 |
| CI03 | 재사용 runner·builder·아키텍처 | ARM 빌더·Function·OCIR digest, 지원 대상별 제한 | 유지 |
| CI04 | lock 기반 의존성·캐시 | Function dependency cache와 복구·격리·정리, 전 런타임 공통 캐시는 아님 | 지원 범위 명시 |
| CI05 | Push·수동·예약 트리거 | BuildAutomation, 외부 제공자/PR 전체는 미지원 | 필요한 제공자만 후속 |
| CI06 | 취소·중복·실행 기한 | BuildControl/빌더 실행 잠금·실행 시간, 대상별 정책 | 유지·회귀 검사 |
| CI07 | 로그·테스트·품질 보고서 | BuildHistory, TestReports의 JUnit/PMD 판독·비교 | 유지 |
| CI08 | 실행 시간·병목 비교 | BuildInsights의 대기·단계 시간, 표본 수 | 유지 |
| CI09 | 산출물 저장·hash·불변 참조 | Registry 전달, 이미지 digest, BuildHandoff | 유지 |
| CI10 | SBOM·SAST·의존성 취약점·서명 | 검사 엔진/정책 게이트의 통합 결과 없음. hash는 서명 증명이 아님 | 외부 검사 결과 연동 후속 |
| CD01 | 환경·리전·구획 경계 | 기존 Context/범위 검사·환경 프로파일 | 유지 |
| CD02 | 실행 전 계획·확인·재검증 | DeploymentOperations 일회용 계획·만료·구성 변경 차단 | 유지 |
| CD03 | 동일 digest 승격·실행 출처 | 운영 서비스와 빌드→배포 연결, 실제 파일/이미지 참조 | 유지 |
| CD04 | Secret/Vault·실행 인증 | 기존 참조 및 범위 검증. 다중 사용자 RBAC 플랫폼은 아님 | 현재 로컬 도구 경계 유지 |
| CD05 | rollout 상태·실제 버전 확인 | OKE Deployment/Pod imageID와 Ready 검증, 클라우드 상태와 분리 | 유지 |
| CD06 | 로그·실패 원인·다음 행동 | 배포 관측/로그/원본 실행 링크 | 화면 연결 점검 |
| CD07 | 이전 버전 복구 | DeploymentRollback 및 digest·현재 배포 재검증 | 유지 |
| CD08 | 배포 후 업무 검증 | 제한된 Kubernetes Job 명세 지원. Job 결과·업무 성공 자동 수집 미완료 | 후속 필수 연결로 명시 |
| CD09 | blue-green/canary·자동 rollback | 모든 대상의 점진 배포 엔진 없음 | OCI/Argo 대상별 선택 연동 |
| CD10 | GitOps drift·자동 조정 | Git 저장/배포 실행은 있으나 지속 조정 엔진은 없음 | Argo CD 등 선택 연동 |
| CD11 | 보호 환경·다중 사용자 승인 | 로컬 신뢰 사용자·CSRF·계획 확인. 조직용 승인/RBAC 없음 | 인터넷 공개 전 별도 필요 |
| M01 | 앱 health·버전·최근 조회 | AgentMonitoring·등록 앱 상태, 대상별 연결 | 유지 |
| M02 | Pod/노드·리소스 압력 | OkeWorkloadHealth·노드 상태와 배포 결과 구분 | 유지 |
| M03 | 요청량·오류율·p95/p99 | RuntimeDiagnostics 일부 누적 지표, 실제 시계열은 외부 APM 책임 | 누적값을 RPS/백분위로 오표시 금지 |
| M04 | 분산 추적·서비스 관계·요청 상세 | Grafana/SigNoz/Pinpoint 설정·제품 화면, 모든 수집 확인 아님 | 외부 분석 화면 재사용 |
| M05 | 로그 검색·상관 ID | OCI/Pod 로그, 에이전트 기록. 전체 로그 저장소 재구현 안 함 | 유지 |
| M06 | JVM/Python 진단·프로파일 | Actuator 스레드 덤프와 일부 지표, Python/전체 힙/JFR 차이 명시 | 실제 지원만 표시 |
| M07 | 설치·계측·인증 참조 | ObservabilitySetup의 설정/다운로드. 설정 저장과 수집 성공 구분 | 지원 범위 화면 보강 |
| M08 | 서비스·시간 범위 상세 이동 | 현재 분석 URL 이동, 일관된 서비스/시간 범위 연결 부족 | 제품별 계약 확인 후 보강 |
| M09 | 운영 경보 목록·발생/억제/심각도 | ONS 빌드 알림은 있으나 Monitoring Alarm 조회 경로 없음 | 이번 구현 |
| M10 | 경보 규칙·전달 대상·변경 이력 | OCI 네이티브 기능 사용 가능, Companion에는 조회 연결 없음 | 이번에 상세 조회·콘솔 연결 |
| M11 | SLO·오류 예산·burn rate | 정책·시계열 저장소·경보 수신처가 필요, 현재 통합 없음 | 제품 운영 목표 확정 후 연동 |
| M12 | 데이터 없음·조회 실패·오래된 값 | 기존 일부 화면에 구분, 신규 경보에도 구분 필요 | 이번 구현 |
| M13 | 보관·비용·수집 보안 | 제품별 설치 안내와 인증 Secret 사용, 비용/retention은 외부 설정 | 자동 비용 추정하지 않음 |
| UX01 | 개요→목록→선택→상세→다음 행동 | 좌측 그룹과 빌드/배포 흐름 있음. APM은 한 화면에 여러 단계 노출 | 실제 화면 점검·개선 |
| UX02 | 범위·선택·시각 유지 | 공통 리전/구획, 일부 쿼리 링크. 전체 경로 회귀 필요 | 이번 점검 |
| UX03 | 정상·빈 결과·오류·권한·미확인 | 화면별 차이, 새 경보는 명시적으로 제공 | 이번 구현·검사 |
| UX04 | 키보드·상태 메시지·레이블 | 공통 컴포넌트 있음. 실제 화면 폭/순서 검증 필요 | 이번 점검 |
| UX05 | 좁은 폭·긴 ID·표 스크롤 | 기존 table-scroll/반응형. 데이터 있는 화면 확인 필요 | 이번 점검 |
| UX06 | 위험 동작·중복 실행 방지·입력 보존 | CSRF/계획 확인 있음. 앱 상태 자동 갱신이 미저장 입력을 지우는 결함 재현 | 자동 조회 입력·전송 보호 보강 |

## 이번 우선 보강

1. 기존 Java 운영 port 패턴으로 `MonitoringAlarms`를 추가해 OCI의 경보 상태/규칙을 읽기 전용으로 조회한다. 신규 경보 생성·수신처 변경·억제 작업은 실행하지 않는다.
2. 현재 리전·구획 경계, 페이지 크기 제한, 조회 시각, FIRING/OK/미확인/억제 상태를 구분한다. 실패를 빈 목록/정상/0건으로 표시하지 않는다. 알람 상세도 현재 구획인지 재검증한다.
3. 앱 모니터링·알림 주제·OCI 원본 화면에서 경보로 이어지는 경로를 제공한다. 목록→상세로 드릴다운하며 긴 원문 규칙·OCID는 상세에 둔다.
4. APM 설정 화면은 도구 선택/연결/계측 확인을 구분하고 지원 신호·설정 저장/수집 성공을 분리한다. 필수 과업과 고급 설치·원문 환경변수를 같은 위계로 나열하지 않는다.
5. 기존 주요 화면도 로컬 직접 실행으로 좁은 폭·키보드·빈 상태·선택 경로를 확인하고 관찰된 결함을 수정한다. 테스트 fixture 화면과 실제 OCI 조회 검증은 구분한다.

기존 작업 폴더와 실행 서비스를 변경하지 않는 별도 worktree에서 구현한다. 테스트 실행은 임시 데이터 경로와 별도 포트를 사용하고 종료한다. Colima/Docker/Podman을 시작하지 않는다. 실제 클라우드 자원 변경·운영 배포는 이 범위에 포함하지 않는다.

## 구현 결과와 남은 작업

이번 변경은 M07·M09·M10의 읽기 전용 조회·M12와 UX01·UX03·UX06을 보강했다. 경보 목록은 선택 구획만 최대 50건씩 읽고 발생·조건 미충족·미확인과 알림 억제를 별개로 표시한다. 상세는 조회한 경보의 구획을 재검증한다. 조회 실패를 정상/0건으로 처리하지 않는다. 경보 변경 이력은 OCI 원본에서 확인한다.

APM은 도구 선택 → 연결 설정 → 계측·수집 확인으로 나눴다. 지원하지 않는 Pinpoint OTLP 메트릭·로그와 단순 수집 미확인을 구분한다. 저장 당시와 현재 구획이 다르면 내부 오류 대신 앱 목록으로 안내한다. 자동 조회는 입력·선택·전송 중 멈춰 미저장 입력을 보존한다.

[운영 경보 사용법](../monitoring-alarms.md)과 [검증 기록](../validation/cicd-monitoring-baseline-2026-11-30.md)을 함께 참고한다. 실 OCI의 IAM·경보 조회와 제품별 실제 수집·알림 수신은 이번 로컬 검증으로 보장하지 않는다.

다음 작업은 다음 순서로 구체화한다.

1. **배포 후 검증 결과**: 기존 Kubernetes Job 실행 ID와 종료 결과·로그·현재 배포 digest를 연결한다. Pod Ready와 업무 검증 성공을 분리한다(CD08).
2. **외부 보안 검사 근거**: 빌드 SHA/digest별 SBOM·취약점·서명/출처 결과를 읽고, 검사 실패·미실행·기한 경과를 구분한 뒤 정책 게이트를 붙인다(CI10). 검사 엔진을 새로 만들지 않는다.
3. **APM 상세 이동·SLO**: 제공자별 서비스·시간 범위 URL 계약을 확인하고, 운영 목표·시계열·수신처가 정해진 서비스부터 연결한다(M08·M11).
4. **선택적 배포 엔진·조직 운영**: 대상별 canary/GitOps와 보호 환경 승인은 별도 요구가 확정될 때 OCI/Argo 등의 기존 기능을 연결한다(CD09–11).

## 비교한 공식 자료 (2026-11-30)

- GitHub Actions: https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/control-deployments — 환경·동시 실행·실행 이력.
- GitLab CI/CD: https://docs.gitlab.com/ci/environments/deployment_safety/ · https://docs.gitlab.com/ci/jobs/job_artifacts/ — 배포 안전·산출물·캐시의 구분.
- Argo CD: https://argo-cd.readthedocs.io/en/stable/user-guide/sync-options/ — 선언적 동기화와 실제 GitOps 경계.
- SLSA: https://slsa.dev/spec/v1.2/build-requirements — 빌드 출처·검증 수준.
- OpenTelemetry: https://opentelemetry.io/docs/concepts/signals/ — 지표·로그·추적 신호.
- Prometheus: https://prometheus.io/docs/practices/alerting/ — 사용자 영향과 행동 가능한 경보.
- Grafana: https://grafana.com/docs/grafana/latest/visualizations/dashboards/build-dashboards/best-practices/ — RED/USE와 개요→상세 구성.
- OCI Monitoring: https://docs.oracle.com/en-us/iaas/Content/Monitoring/Concepts/monitoringoverview.htm · https://docs.oracle.com/en-us/iaas/Content/Monitoring/Tasks/list-alarm-status.htm — 상태·전달·억제.
- WCAG: https://www.w3.org/WAI/WCAG22/Understanding/status-messages.html · https://www.w3.org/WAI/WCAG22/Understanding/error-identification — 상태 전달·오류 식별.
