# 공통 UI로 배포·앱 운영 화면 정렬하기

같은 작업은 같은 HTML 컴포넌트와 CSS 클래스로 표시해 버튼 정렬·입력 간격·상태 표현을 일관되게 만든다. 2026-11-30 사용자 첨부 배포 실행 화면에서 새 구성 버튼의 줄바꿈, 결과보다 먼저 나오는 가로 전체 복구 버튼, 긴 소개·실행·이력 혼재를 확인했다.

## 공통 요소와 적용 순서

기존 `ui-button`·`ui-control`·`form-field`·`section-stack`과 `ui-help`·`UiTerms`를 재사용한다. 기존 작업 폴더의 미커밋 `fragments/ui.html`에 있는 폼 매크로도 확인했으며 원본은 수정하지 않는다. mobile-foundation의 토큰·버튼·목록·상세 분리 원칙을 확인했다. Jinja/Python 런타임을 Java/Thymeleaf 앱에 추가하지 않고 기존 Java 템플릿 방식으로 같은 역할을 구성한다.

- `fragments/ui.html`: 제목/설명/동작, 섹션 제목/동작, 링크 버튼, 입력 필드, 상태 배지, 빈 상태를 제공한다. 개별 화면은 내용·URL·옵션만 전달한다.
- `ui-components.css`: 간격·높이·줄바꿈·포커스·버튼 너비·표 셀을 공통으로 정의한다. 전체 너비 버튼은 명시적으로 선택한다. 페이지별 인라인 정렬 CSS를 만들지 않는다.
- `UiTerms`: 시장·OCI 용어가 내부 용어와 다르면 `시장 용어(내부 용어)` 순서로 중앙에서 표시한다. 원래 API·리소스 식별자는 변경하지 않는다. 의미가 다른 용어를 억지로 같은 말로 바꾸지 않는다.
- 먼저 배포 실행/결과를 공통 요소로 고친다. 선택 전에는 파이프라인 선택·준비 조건, 선택 후에는 결과·상태·다음 행동을 우선한다. 새 구성과 롤백은 보조 동작이다. 실행 확인·CSRF·만료 티켓 검사는 유지한다.
- 앱 모니터링은 목록→상세→등록으로 나누고 동일 컴포넌트를 소비한다. 목록에서 조회하지 않은 건강 상태를 만들어 표시하지 않는다. 리소스 등록은 관리 항목으로 접는다.

## 새 화면에서 사용하기

페이지는 `layout :: head`로 공통 스타일을 로드하고 main에 `ui-page`를 적용한다. 제목은 `pageHeader(title, description, actions)`, 카드 제목은 `sectionHeader(title, actions)`를 사용한다. 동작 슬롯의 루트에는 `ui-actions`를 붙인다. 버튼을 또 다른 일반 div로 감싸 정렬 규칙을 끊지 않는다. 링크는 `link(label, url, primary)`, 폼은 `textField`/`selectField`/`submit`, 선택 목록은 `listItem(url, title, meta, description, action)`을 사용한다.

입력과 조회 버튼은 `ui-filter`, 여러 입력은 `ui-form-grid`, 이름·값 요약은 `ui-facts`, 선택 목록은 `ui-item-list`, 체크박스는 `ui-check`로 구성한다. 기본 버튼은 내용 너비이고 전체 너비가 필요한 경우에만 `ui-button--block`을 지정한다. 상태는 `status(state)`를 사용하며 알 수 없는 코드는 중립색으로 표시한다.

용어는 `@uiTerms.get(key).displayName()`을 사용한다. Thymeleaf의 fragment 인자에서는 bean 접근이 제한되므로, 필요한 값은 바깥 `th:block th:with`에서 계산해 문자열 인자로 넘긴다. `th:if`와 `th:replace`를 같은 태그에 겹치지 않고 조건을 바깥 블록에 둔다. 실제 예제는 `deployment-runs.html`과 `agent-connections.html`에 있다.

## 완료 기준

실제 템플릿 검사로 상태/용어/공통 요소 사용과 실행 보호를 확인한다. 샘플 서버의 성공·실패·빈 상태를 데스크톱과 390px 폭에서 육안 확인하고 버튼·필드·포커스·긴 이름을 검사한다. 공통 CSS의 영향을 받는 빌드/APM 화면도 확인한다. 샘플 화면은 실 OCI 조회·알림 수신·배포 성공의 증거가 아니다. 검증 서버는 직접 Java로 실행하고 종료·정리한다.

## 공식 기준과 제품별 선택

GOV.UK Design System의 폼·동작·요약 구조를 아래처럼 대응시킨다. GOV.UK 패키지를 설치하거나 외형 전체를 복제한 구현은 아니다. 현재 서버 템플릿·OCI 메뉴 구조·브랜드색을 유지한다.

| 공식 기준 | 적용 | 제품별 선택 |
|---|---|---|
| [Button](https://design-system.service.gov.uk/components/button/) — 주요 행동을 분명히 하고 보조 행동과 구분 | 결과 화면의 주요 행동은 앱 상태/로그. 새 구성·롤백은 보조 영역. 폼 실행 버튼은 입력 행 아래/끝에서 정렬 | `ui-actions` 간격 8px, 일반 버튼 최소 높이 40px. 이 수치는 GOV.UK 규격을 인용한 값이 아님 |
| [Layout](https://design-system.service.gov.uk/styles/layout/) — 작은 폭부터 단일 열, 내용에 맞는 폭 | `ui-filter` 줄바꿈, 모바일 앱 목록과 입력 단일 열, 상세 표는 별도 가로 스크롤 | 기존 관리 콘솔의 좌측 메뉴·넓은 표 구조 유지. 700px 분기와 24px 섹션 간격은 제품 선택 |
| [Summary list](https://design-system.service.gov.uk/components/summary-list/) — 의미 있는 이름·값 구조 | 앱 상태·버전·조회 시각을 `dl/dt/dd`로 표현 | 시각적 배치는 `ui-facts` 그리드 |
| 기존 [WCAG 상태 메시지 기준](https://www.w3.org/WAI/WCAG22/Understanding/status-messages.html) | 상태 문구와 색을 함께 사용, 결과 상태 메시지·공통 포커스 표시 | 접근성 적합성 인증은 아님. 최종 캡처·키보드 검증 필요 |

[검증 기록](../validation/common-ui-layout-2026-11-30.md)에 통과한 검사와 아직 확인하지 못한 항목을 구분한다.

이후 배포 후 업무 검증 결과 → 보안 검사 근거 → APM 상세 이동·SLO를 각각 다룬다. 전체 기능 범위는 [40개 기준표](cicd-monitoring-baseline.md)를 참고한다.
