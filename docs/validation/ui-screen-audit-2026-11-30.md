# 화면 배치 점검 · 2026-11-30

화면마다 반복되던 정렬·간격 문제를 공통 CSS와 폼 클래스로 보완했다. 독립 화면 템플릿 52종의 대표 상태를 데스크톱 1280px·모바일 390px에서 비교했다. 이 문서는 확인 범위와 재현 절차를 제공한다.

## 범위와 증거

- 전체 HTML 템플릿 75개 중 독립 화면 52종, 공통 조각 23개다. 공통 조각은 이를 사용하는 화면에서 확인했다.
- 전체 테스트의 선택적 HTML 내보내기로 214개 응답을 수집했다. 214개는 데이터·권한·오류 분기를 포함한 렌더링 결과 수이며, 각각을 수동 점검했다는 뜻은 아니다. 이후 수정 확인을 위해 일부 응답을 추가 수집했다.
- 52종 모두 대표 상태의 두 너비 배치를 시각적으로 확인했다. 앱 목록·등록·상세, 빌드 작업 목록·새 작업, 리소스·소스, 서비스 생성의 주요 템플릿 분기도 추가 확인했다.
- 긴 빌드 설정·Functions·빌드 작업·OKE 설정·환경 프로파일은 중간 영역도 확인했다. 모든 펼침 상태와 모든 마법사 단계를 조작한 것은 아니다.
- 화면은 MockMvc가 실제 컨트롤러와 Thymeleaf로 렌더링한 테스트 데이터다. 비교 도구는 현재 소스의 CSS·JS를 사용하며 API 연결과 폼 제출을 차단한다. 실제 OCI의 데이터·권한·실행 결과 검증을 대신하지 않는다.
- `build-trigger-created`는 POST 결과의 테스트 전용 화면이다. 실제 webhook을 만들지 않고 동일 템플릿을 별도 fixture로 렌더링했다.
- `home`, `project`, `edit`, `pipelines`는 레거시 프로젝트 모드 화면도 포함한 점검이다.

## 수정 내용

| 문제 | 공통 보완 |
| --- | --- |
| 설명 길이에 따라 다열 폼의 입력 위치가 달라짐 | `.build-field-grid` 위쪽 정렬, 내부 도구 모음 전체 열 사용 |
| 모바일에서 선택 요약이 긴 입력 폼을 가림 | `.task-selection-summary`의 sticky 배치 해제 |
| 버튼·도구 모음·다음 카드가 붙음 | 공통 인접 요소 간격과 `.ui-filter`, `.ui-actions` 사용 |
| 긴 내용이 열 너비를 밀어냄 | 콘텐츠·컬럼 자식의 최소 너비 제한 해제와 최대 너비 적용 |
| 모바일의 긴 제목이 지나치게 커짐 | 공통 제목 크기·줄바꿈 조정 |
| 리전 선택이 없는 헤더에도 불필요한 빈 높이가 생김 | 범위 선택기 없는 공통 헤더 높이·배치 조정 |
| IAM 오류가 없는데 빈 코드 상자가 표시됨 | 오류 문자열이 있을 때만 표시 |

`operating-services`, `nodeport-access`, `oke-api-access`, `service-onboarding`, `build-trigger-created`는 기존 공통 클래스를 사용하도록 마크업을 정리했다. 화면별 정렬용 inline CSS를 추가하지 않았다.

## 대표 화면 확인표

모든 행의 “확인”은 1280px·390px 대표 상태의 배치 확인을 뜻한다. 테이블은 컨테이너 안의 가로 스크롤을 허용한다. URL의 식별자는 테스트용 자리표시자다.

| 템플릿 | 대표 요청 | 배치 |
| --- | --- | --- |
| `agent-connections` | `GET /agents/connections` | 확인 |
| `agent-monitoring` | `GET /agents` | 확인 |
| `arm-build` | `GET /builds/arm` | 확인 |
| `backup-policies` | `POST /backups/policies/preview` | 확인 |
| `build-automation` | `GET /builds/automation` | 확인 |
| `build-configure` | `GET /builds/configure` | 확인 |
| `build-functions` | `GET /builds/functions` | 확인 |
| `build-insights` | `GET /builds/insights` | 확인 |
| `build-project-resources` | `GET /builds/project-resources` | 확인 |
| `build-projects` | `GET /builds` | 확인 |
| `build-registry` | `GET /builds` | 확인 |
| `build-settings` | `GET /builds/settings` | 확인 |
| `build-tasks` | `GET /builds/tasks` | 확인 |
| `build-topics` | `GET /builds` | 확인 |
| `build-trigger-created` | `GET /__ui-audit/trigger` | 확인 |
| `builds` | `GET /builds` | 확인 |
| `catalog` | `GET /sources` | 확인 |
| `container-preparation` | `GET /environments/containers` | 확인 |
| `deployment-environments` | `GET /deployments` | 확인 |
| `deployment-observation` | `GET /deployments/observe` | 확인 |
| `deployment-rollback` | `GET /deployments/rollback` | 확인 |
| `deployment-runs` | `GET /deployments/runs` | 확인 |
| `deployment-setup` | `POST /deployments/configure/preview` | 확인 |
| `edit` | `GET /projects/{project}/edit` | 확인 |
| `environment-profiles` | `GET /settings/profiles` | 확인 |
| `error` | `POST /settings/profiles/import` | 확인 |
| `guides` | `GET /guides` | 확인 |
| `home` | `GET /` | 확인 |
| `login` | `GET /login` | 확인 |
| `monitoring-alarm-detail` | `GET /monitoring/alarms/alarm` | 확인 |
| `monitoring-alarms` | `GET /monitoring/alarms` | 확인 |
| `nodeport-access` | `GET /environments/oke/nodeport` | 확인 |
| `observability-setup` | `GET /agents/connections/observability` | 확인 |
| `oke-api-access` | `GET /environments/oke/access` | 확인 |
| `oke-connection` | `GET /agents/connections/oke` | 확인 |
| `oke-deployment-setup` | `GET /deployments/oke/configure` | 확인 |
| `oke-logs` | `GET /agents/connections/logs` | 확인 |
| `oke-preparation` | `GET /environments/oke` | 확인 |
| `oke-workload-access` | `GET /deployments/oke/access` | 확인 |
| `operating-service-error` | `GET /services/new` | 확인 |
| `operating-services` | `GET /services` | 확인 |
| `operation-error` | `GET /backups/policies` | 확인 |
| `pipeline-iam` | `GET /builds/iam` | 확인 |
| `pipelines` | `GET /projects/{project}/pipelines` | 확인 |
| `project` | `GET /projects/{project}` | 확인 |
| `readiness` | `GET /readiness` | 확인 |
| `runtime-diagnostics` | `GET /agents/connections/diagnostics` | 확인 |
| `service-onboarding` | `GET /services/new/source` | 확인 |
| `service-releases` | `GET /services/releases` | 확인 |
| `source-push` | `GET /sources/push` | 확인 |
| `vm-sizing` | `GET /environments/sizing` | 확인 |
| `volume-backups` | `GET /backups` | 확인 |

## 자동 검증

- Java 전체 검증: 498개, 실패·오류 0. 일반 실행은 6개 건너뜀, 캡처 프로파일 실행은 5개 건너뜀(캡처 전용 fixture 테스트 포함 여부 차이).
- JSON·로그 표시 및 자동 새로고침 JavaScript: 10개 통과.
- 값 표시 정적 점검: 템플릿 75개, 표 55개, 값 블록 117개, 오류 0.
- 테스트 전용 캡처·fixture 클래스는 배포 JAR에 포함하지 않는다.

## 재현

Java 21과 저장소의 Maven wrapper를 사용한다. 아래 디렉터리는 예시이며 로컬 임시 경로로 지정한다. 내보낸 HTML은 테스트 데이터가 포함되므로 저장소에 커밋하지 않는다.

```sh
./mvnw -B -Dspring.profiles.include=ui-audit-capture \
  -Dcompanion.ui-audit-dir=/tmp/oci-ui-audit verify
python3 scripts/serve-ui-audit.py /tmp/oci-ui-audit
```

표시된 loopback URL에서 화면을 선택한다. `/compare/<template>`은 대표 응답을, `?state=<manifest의 id>`는 같은 템플릿의 다른 응답을 연다. `?at=middle&expand=true`는 펼침 내용을 포함한 중간 배치 확인용이다. `manifest.json`의 상태 수는 CSRF·시각 등 동적 값 때문에 실행마다 달라질 수 있다.

## 검증 한계와 남은 확인

- 실제 OCI 생성·삭제·빌드·배포·복구 버튼, 모든 IAM 권한 조합, 모든 데이터 길이, 모든 마법사 단계는 이번 배치 점검에서 실행하지 않았다.
- 브라우저 엔진별 차이, 실제 휴대전화의 터치·키보드, 접근성 보조 도구의 전체 탐색은 별도 확인이 필요하다.
- 8091 실행본에 수정 JAR(`2262af9`)을 적용했고 제공되는 공통 CSS와 소스가 같은지 확인했다. 실제 프로파일로 리소스 조회, 기존 서비스 기반 새 서비스 폼, `sustena-c` 릴리스 설정 화면을 브라우저에서 확인했다. 자동 배포는 비활성 상태다. 실행 경로·데이터·이전 JAR·백업·검증은 로컬 실행 메타데이터로 추적한다.
