# 긴 표 값과 JSON을 원문 손실 없이 확인하기

긴 식별자와 JSON 로그를 공통 표시기로 읽고 원문을 확인·복사할 수 있도록 보강했다. 아래 목록은 전체 템플릿의 정적 검사 결과이며, 모든 OCI 리소스의 실제 데이터를 조회했다는 의미는 아니다.

## 확인 결과

- 템플릿 74개를 검사했고, 표·값 영역이 있는 50개에서 표 54개와 값 영역 116개를 분류했다. 공통 표/스크롤, 헤더 scope, pre 형식 미지정 오류는 0건이다.
- 116개는 일반 텍스트 83개, 편집 입력 24개, JSON 혼합 로그 5개, JSON 자동 판별 2개, 명시 JSON 1개, JSON 파일 입력 1개다. 명령·YAML·XML·입력 폼을 JSON으로 변환하지 않는다.
- 동적 PMD 표도 공통 표/스크롤을 사용한다. 동적 헤더에 scope를 지정하고 XML/오류 원문 영역은 plain으로 명시했다. 이 동적 표는 서버 템플릿 54개에 중복 산입하지 않았다.
- Java verify: 468개 실행, 실패/오류 0, 건너뜀 5. Node: 10개 통과. actionlint와 diff 공백 검사를 통과했다.
- 격리된 브라우저 샘플에서 배포 성공 결과·로그 표, 나노초 UTC 시각, 21자리 정수, 중복 키, 한글, escape, null/false/0/빈 문자열, HTML처럼 보이는 문자열의 텍스트 표시를 확인했다. 원문 전환·정렬 복원·클립보드 성공 응답을 확인했고, 잘린 JSON은 원문과 안내를 유지했다.
- 동적 빌드/Function 갱신 코드는 동일 표시기에 연결했지만 실제 Function 실행을 새로 만들지는 않았다. 모든 클라우드 데이터 조합·권한 조합·모바일 장치를 검증한 것으로 보지 않는다.

## 실제 8091 화면 확인

- 사용자 지정 배포 실행 상세: web/race 기대 digest와 실제 imageID 전체 표시, 각각 Ready, OCI 성공과 업무 검증 미확인 구분, Stage/Environment/Artifact JSON 로그 들여쓰기 및 기존 마스킹 유지.
- Edge 데스크톱과 390px 에뮬레이션: 제목·툴바 줄바꿈, 표 내부 가로 스크롤, 페이지 폭 안에서의 카드 표시 확인. 실기기 전수 검증은 아니다.
- 리소스 조회, 배포 환경 목록·환경 상세: 실제 OKE 환경 행과 긴 클러스터 식별자 확인.
- 빌드 이력: 기존 실패 실행 3행, UTC 시각, 단계별 상태·소요 시간 표, 비동기 조회된 로그 26행 표시 확인. 기존 빌드 실패 상태를 정상으로 바꾸지 않았다.
- 앱 목록과 백업: 현재 범위의 등록 앱 0개·백업 0개 빈 상태 확인. 실제 데이터가 없는 표의 긴 값 검증은 코드/포맷 검사 범위다.
- 실제 OCI 빌드·배포·롤백·백업 생성은 실행하지 않았다. 기존 상대 경로와 데이터 디렉터리를 유지해 8091 서비스를 교체했다.
- 실제 Java 객체 덤프 중괄호를 JSON 오류로 오인하던 판별을 보완하고, 덤프 내부 여러 줄 JSON도 정렬하는 회귀 검사를 추가했다.

## 빌드 화면·내비게이션 보정

실제 빌드 화면 피드백을 반영해 결과 앞에 중복되던 버튼 행·탭·5단계 탐색을 줄였다. 빌드 이력에서는 공통 제목/동작 행, 접을 수 있는 파이프라인 선택, 이력 표를 먼저 보여준다. 준비 상태·명세·자동 실행·ARM 빌드는 선택 패널 안에서 접근한다. 실패한 모든 빌드에 무조건 권한 오류 안내를 띄우던 문구를 제거하고 실제 실패 메시지는 보존했다.

공통 버튼의 강제 align-self가 grid 기반 상단 바 버튼까지 위로 붙이던 규칙을 제거했다. 상단 바가 측정한 --topbar-height를 로고 높이에도 적용해 경계를 맞췄다. 리전/구획 라벨과 입력은 공통 세로 배치를 사용하며 적용 버튼은 입력 기준선에 정렬한다. 셸 스타일은 app.css가 담당한다. 접힌 메뉴에도 이름이 남도록 summary에 접근성 이름을 지정했다.

Edge 샘플 화면에서 데스크톱·1024px·390px, 사이드바 접기/펼치기와 접힌 아이콘으로 확장, 모바일 메뉴의 상단 바 아래 위치와 Escape 닫기를 확인했다. 선택 설명이 붙는 필터도 두 입력과 조회 버튼의 기준선이 맞는 것을 확인했다. 기존 설명 표시기가 ui-filter를 인식하도록 공통 수정했다.

Java 회귀 검사에서 빌드 이력에 중복 탐색이 없고 일반 테스트 실패에 권한 오류 문구를 생성하지 않으며 실제 실패 메시지는 남는 것을 확인한다.

## 다시 실행하기

```sh
python3 scripts/audit-ui-values.py
python3 scripts/audit-ui-values.py --json
node --test scripts/read-only-refresh.test.mjs scripts/value-format.test.mjs
./scripts/build.sh
```

## 템플릿별 전체 목록

| 템플릿 | 표 | 값 영역 | 형식별 개수 |
|---|---:|---:|---|
| [agent-connections.html](../../src/main/resources/templates/agent-connections.html) | 4 | 0 | — |
| [agent-monitoring.html](../../src/main/resources/templates/agent-monitoring.html) | 2 | 0 | — |
| [arm-build.html](../../src/main/resources/templates/arm-build.html) | 0 | 3 | editable-text: 1, plain: 2 |
| [backup-help.html](../../src/main/resources/templates/backup-help.html) | 0 | 4 | plain: 4 |
| [backup-policy-schedules.html](../../src/main/resources/templates/backup-policy-schedules.html) | 1 | 0 | — |
| [build-automation.html](../../src/main/resources/templates/build-automation.html) | 2 | 2 | plain: 2 |
| [build-create-stage.html](../../src/main/resources/templates/build-create-stage.html) | 0 | 1 | plain: 1 |
| [build-functions.html](../../src/main/resources/templates/build-functions.html) | 1 | 5 | auto: 2, log: 1, plain: 2 |
| [build-insights.html](../../src/main/resources/templates/build-insights.html) | 2 | 0 | — |
| [build-project-resources.html](../../src/main/resources/templates/build-project-resources.html) | 2 | 2 | plain: 2 |
| [build-projects.html](../../src/main/resources/templates/build-projects.html) | 1 | 2 | plain: 2 |
| [build-registry.html](../../src/main/resources/templates/build-registry.html) | 2 | 7 | editable-text: 2, plain: 5 |
| [build-settings.html](../../src/main/resources/templates/build-settings.html) | 1 | 4 | editable-text: 1, plain: 3 |
| [build-specification.html](../../src/main/resources/templates/build-specification.html) | 0 | 5 | editable-text: 3, plain: 2 |
| [build-topics.html](../../src/main/resources/templates/build-topics.html) | 1 | 2 | plain: 2 |
| [builds.html](../../src/main/resources/templates/builds.html) | 5 | 11 | editable-text: 1, log: 1, plain: 9 |
| [catalog.html](../../src/main/resources/templates/catalog.html) | 3 | 1 | plain: 1 |
| [container-permissions.html](../../src/main/resources/templates/container-permissions.html) | 0 | 3 | plain: 3 |
| [container-preparation.html](../../src/main/resources/templates/container-preparation.html) | 3 | 7 | editable-text: 3, json: 1, log: 1, plain: 2 |
| [deployment-environments.html](../../src/main/resources/templates/deployment-environments.html) | 3 | 2 | plain: 2 |
| [deployment-image-evidence.html](../../src/main/resources/templates/deployment-image-evidence.html) | 1 | 0 | — |
| [deployment-observation.html](../../src/main/resources/templates/deployment-observation.html) | 1 | 0 | — |
| [deployment-permissions.html](../../src/main/resources/templates/deployment-permissions.html) | 0 | 1 | plain: 1 |
| [deployment-preflight.html](../../src/main/resources/templates/deployment-preflight.html) | 1 | 0 | — |
| [deployment-rollback.html](../../src/main/resources/templates/deployment-rollback.html) | 0 | 1 | plain: 1 |
| [deployment-runs.html](../../src/main/resources/templates/deployment-runs.html) | 4 | 1 | log: 1 |
| [deployment-setup.html](../../src/main/resources/templates/deployment-setup.html) | 0 | 8 | editable-text: 7, plain: 1 |
| [environment-profiles.html](../../src/main/resources/templates/environment-profiles.html) | 0 | 1 | json-file: 1 |
| [guides.html](../../src/main/resources/templates/guides.html) | 0 | 1 | plain: 1 |
| [monitoring-alarm-detail.html](../../src/main/resources/templates/monitoring-alarm-detail.html) | 0 | 1 | plain: 1 |
| [monitoring-alarms.html](../../src/main/resources/templates/monitoring-alarms.html) | 1 | 0 | — |
| [observability-setup.html](../../src/main/resources/templates/observability-setup.html) | 1 | 1 | plain: 1 |
| [oke-deployment-setup.html](../../src/main/resources/templates/oke-deployment-setup.html) | 1 | 10 | editable-text: 4, plain: 6 |
| [oke-logs.html](../../src/main/resources/templates/oke-logs.html) | 0 | 1 | log: 1 |
| [oke-permissions.html](../../src/main/resources/templates/oke-permissions.html) | 0 | 4 | plain: 4 |
| [oke-preparation.html](../../src/main/resources/templates/oke-preparation.html) | 1 | 2 | plain: 2 |
| [oke-workload-access.html](../../src/main/resources/templates/oke-workload-access.html) | 0 | 2 | plain: 2 |
| [operating-services.html](../../src/main/resources/templates/operating-services.html) | 0 | 3 | editable-text: 1, plain: 2 |
| [permissions.html](../../src/main/resources/templates/permissions.html) | 0 | 4 | plain: 4 |
| [pipeline-iam.html](../../src/main/resources/templates/pipeline-iam.html) | 0 | 4 | editable-text: 1, plain: 3 |
| [pipelines.html](../../src/main/resources/templates/pipelines.html) | 1 | 0 | — |
| [project.html](../../src/main/resources/templates/project.html) | 1 | 0 | — |
| [report-storage.html](../../src/main/resources/templates/report-storage.html) | 0 | 2 | plain: 2 |
| [runtime-diagnostics.html](../../src/main/resources/templates/runtime-diagnostics.html) | 2 | 2 | plain: 2 |
| [service-onboarding.html](../../src/main/resources/templates/service-onboarding.html) | 0 | 1 | plain: 1 |
| [source-onboarding.html](../../src/main/resources/templates/source-onboarding.html) | 2 | 1 | plain: 1 |
| [ui-help.html](../../src/main/resources/templates/ui-help.html) | 0 | 2 | plain: 2 |
| [vm-capacity.html](../../src/main/resources/templates/vm-capacity.html) | 1 | 0 | — |
| [vm-sizing.html](../../src/main/resources/templates/vm-sizing.html) | 1 | 2 | plain: 2 |
| [volume-backups.html](../../src/main/resources/templates/volume-backups.html) | 2 | 0 | — |

설계·한도·참조 기준: [표와 구조화된 값](../design/table-json-values.md). 원문 복사는 서버에서 기존 마스킹을 적용한 화면 원문이며 비밀값을 복원하지 않는다.
