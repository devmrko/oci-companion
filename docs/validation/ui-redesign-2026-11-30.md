# 전체 공통 UI 개편

운영 서비스에만 적용했던 화면 밀도와 공통 구성을 전체 업무 화면으로 확장했다. 제목·버튼·입력·표·탐색의 모양을 통일하고, 빌드 작업과 운영 정보는 필요한 상세를 펼치거나 상세 화면으로 이동하도록 정리했다.

## 적용 내용

| 영역 | 변경 |
| --- | --- |
| 전체 52종 화면 | 동일한 테마 파일 로드. 업무 화면 49종과 독립 결과·오류 화면 2종에 공통 화면·제목 구성 적용, 로그인에는 별도 연결 카드 구성 유지 |
| 상단·사이드바 | 남색 상단 바, 파란 선택 상태, 동일한 SVG 아이콘. 데스크톱의 범위 선택은 한 줄 유지 |
| 제목·본문·간격 | 본문 14px, 업무 제목 24px, 모바일 제목 22px. 버튼·입력·카드·표의 공통 간격과 테두리 적용 |
| 빌드 작업 | 이름·산출물·실행·이력을 먼저 표시. 소스·설정·관리·삭제는 구성 펼침에 분리 |
| 프로젝트·소스 | 프로젝트 추가와 소스 등록을 별도 펼침으로 분리해 목록 조회와 생성 입력을 구분 |
| 앱 모니터링 | 앱 상태는 바로 표시하고 OCI 리소스·사용 노드·경고 이벤트는 펼침으로 조회 |
| 기타 빌드·배포·백업·환경·오류 화면 | 공통 제목·테마·폼·표 스타일 적용. 기존 상세 이동·미리보기·실행 확인 절차 유지 |

`ui-theme.css`는 시각 토큰과 기존 공통 요소의 스타일을 담당한다. 기존 `app.css`의 레이아웃, `ui-components.css`의 컴포넌트 계약, `fragments/ui`의 제목·버튼·상태를 재사용한다. 개별 페이지에 정렬용 inline CSS나 새 JavaScript 프레임워크를 추가하지 않았다. 새로 인증 없이 제공하는 파일은 테마 CSS와 아이콘 SVG 두 정적 자산이다.

## 기준과 제품별 선택

[Carbon의 제품용 타이포그래피](https://www.carbondesignsystem.com/building-blocks/foundations/typography/type-sets)의 14px 본문과 작업 중심의 정보 밀도를 참고했다. [공통 셸](https://www.carbondesignsystem.com/building-blocks/core/components/ui-shell-header/specifications)과 [표 구성](https://www.carbondesignsystem.com/building-blocks/core/components/data-table/specifications)을 공통 요소의 기준으로 사용했다.

Carbon 패키지를 설치하거나 Carbon과 완전히 같게 만들었다는 뜻은 아니다. 남색·파랑 팔레트, 60px 상단 바, 6px 카드 모서리, 기존 시스템 글꼴은 OCI Companion의 선택이다. DB Companion의 로컬 공통 템플릿·CSS에서 목록→상세와 정보 분리 방식을 참고했고 해당 프로젝트는 수정하지 않았다. mobile-foundation의 CSS 토큰을 확인해 간격 단계·모바일 입력 16px·safe-area·동작 축소 원칙을 반영했다. Jinja 컴포넌트를 Thymeleaf 프로젝트에 중복 이식하지 않았다.

## 검증 결과

- 전체 Java 502개, 실패·오류 0, 캡처 프로파일 skip 5. 렌더링 중 발견한 공통 제목 인수 평가 오류는 템플릿에서 값을 먼저 구하는 방식으로 수정했고 보안 제한을 완화하지 않았다.
- JavaScript 10개 통과. 자동 갱신과 JSON 원본 보존 검증을 포함한다.
- 224개 렌더링 응답의 독립 화면 52종 모두 테마를 참조한다. 응답 수는 CSRF·시각 등 동적 값으로 실행마다 달라질 수 있다.
- 표·값 표시 점검: 템플릿 75개, 표 57개, 값 블록 118개, 오류 0.
- 이전 렌더링 응답과 비교한 폼의 action·HTTP method 목록에서 사라진 경로 0개. 전체 입력값·모든 동작의 동일성을 입증하는 검사는 아니다.
- 로그인 전 테마·아이콘 응답 검증, actionlint·gitleaks·공백 오류 검사를 수행했다.
- 주요 색 조합의 계산 대비: 본문/흰색 14.47:1, 보조 글자/흰색 6.01:1, 파란 버튼/흰색 6.11:1. 일부 토큰 검사이며 WCAG 전체 적합성 검증이 아니다.

## 시각·운영 검증 한계

사용자는 컴퓨터에서 작업 중이며 화면 잠금 상태가 아니다. 기존 브라우저를 조작하지 않고 격리 브라우저로 확인하려 했으나 브라우저 접근 호스트가 unavailable을 반환했다. 따라서 이번 전체 개편을 실제 브라우저에서 전수 시각 검증했다고 주장하지 않는다. 52종은 테마 참조와 렌더링을 검증한 범위다. 화면 너비별 실제 배치·초점 이동·터치·브라우저 엔진 차이는 추가 시각 확인이 필요하다.

실제 클라우드 생성·빌드·배포·삭제는 이번 UI 확인에서 실행하지 않는다. 8091의 JAR·CSS·아이콘 반영 여부와 데이터·이전 실행본 백업은 로컬 실행 메타데이터로 추적한다.

## 렌더링 적용 목록

아래 “적용”은 공통 테마가 렌더링 결과에 포함됐다는 뜻이며, 화면별 시각 검증 완료를 뜻하지 않는다.

| 템플릿 | 공통 테마 |
| --- | --- |
| `agent-connections` | 적용 |
| `agent-monitoring` | 적용 |
| `arm-build` | 적용 |
| `backup-policies` | 적용 |
| `build-automation` | 적용 |
| `build-configure` | 적용 |
| `build-functions` | 적용 |
| `build-insights` | 적용 |
| `build-project-resources` | 적용 |
| `build-projects` | 적용 |
| `build-registry` | 적용 |
| `build-settings` | 적용 |
| `build-tasks` | 적용 |
| `build-topics` | 적용 |
| `build-trigger-created` | 적용 |
| `builds` | 적용 |
| `catalog` | 적용 |
| `container-preparation` | 적용 |
| `deployment-environments` | 적용 |
| `deployment-observation` | 적용 |
| `deployment-rollback` | 적용 |
| `deployment-runs` | 적용 |
| `deployment-setup` | 적용 |
| `edit` | 적용 |
| `environment-profiles` | 적용 |
| `error` | 적용 |
| `guides` | 적용 |
| `home` | 적용 |
| `login` | 적용 |
| `monitoring-alarm-detail` | 적용 |
| `monitoring-alarms` | 적용 |
| `nodeport-access` | 적용 |
| `observability-setup` | 적용 |
| `oke-api-access` | 적용 |
| `oke-connection` | 적용 |
| `oke-deployment-setup` | 적용 |
| `oke-logs` | 적용 |
| `oke-preparation` | 적용 |
| `oke-workload-access` | 적용 |
| `operating-service-error` | 적용 |
| `operating-services` | 적용 |
| `operation-error` | 적용 |
| `pipeline-iam` | 적용 |
| `pipelines` | 적용 |
| `project` | 적용 |
| `readiness` | 적용 |
| `runtime-diagnostics` | 적용 |
| `service-onboarding` | 적용 |
| `service-releases` | 적용 |
| `source-push` | 적용 |
| `vm-sizing` | 적용 |
| `volume-backups` | 적용 |
