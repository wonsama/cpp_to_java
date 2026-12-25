# N명 동시 작업 및 중첩 프로시저 전환 검토

- **작성 일시 (KST):** `2026-12-25 22:04 +09:00`
- **검토 대상:** [AGENTS.md](../AGENTS.md) 기반 6-Agent 전환 체계 (`state/`, `history/`, `src/`, `.wave`)
- **검토 질문:** 작업을 N명이 동시에 진행하고, 할당받은 Package 내 일부 프로시저가 중첩되는 경우 현재 구조로 진행해도 문제가 없는가?

---

## 1. 결론

**현재 구조 그대로 N명이 동시에(특히 프로시저가 일부 중첩된 상태로) 작업하면 충돌이 발생합니다.**

현재 저장소는 **단일 Coordinator(1세션) + 내부 Subagent 병렬**에는 안전하도록 설계되어 있으나, **N명의 개발자가 각자 Git 브랜치/AI 세션에서 동시에 `/wave`를 실행**하면 구조적 충돌이 발생합니다.

- **현행 그대로 N명 동시 + 중첩 작업:** 비권장 (`ID·코드 중복`, `state/*.md`·`HTML` 상시 Git 충돌, 순환 참조/오판 위험)
- **운영 규칙·구조 보완 후 (아래 §4 적용):** 안정적 병렬 전환 가능

---

## 2. 핵심 충돌 지점

| # | 충돌 지점 | 위험도 | 현재 구조에서 발생하는 문제 |
| :-: | :--- | :---: | :--- |
| **1** | **중첩 프로시저·공통 테이블 동시 수정** | 높음 | 같은 `PROC_*`나 공통 테이블(`TB_CUST`, `TB_ITEM`, `SEQ_*`)을 각자 구현하면서 `~ReadMapper`/`~CudMapper`, `DTO`, `1Lv`/`2Lv`가 서로 다른 이름·시그니처로 중복 생성되고 비즈니스 분기·예외 코드가 갈라짐 |
| **2** | **`state/*.md` 단일 파일 & 순차 ID 충돌** | 높음 | 독립 세션마다 `02_core_mapper_lv1`이 별도로 돌아 `registry.md` 실시간 선조회가 깨짐. `CT-022`, `RG-028`, `REQ-001`, `DBF-006`, `UC-DDL-10` 같은 순차 번호가 브랜치마다 중복 채번되고 `state/call_tree.md`, `state/registry.md`에서 Git 충돌 발생 |
| **3** | **자동 생성 HTML & `history/INDEX.md` 상시 충돌** | 중~높음 | `state/*.html` 5개, `history/index.html`, `history/INDEX.md`가 모든 작업마다 갱신(`source_sha256` 주석·집계치 포함)되어 병합 시 거의 매번 충돌 |
| **4** | **호출 그래프 / `Call Depth` / `[EX-DEAD]` 오판** | 중~높음 | 각자 담당 패키지만 보고 Wave 0을 실행하면 타 패키지 호출을 `확인 필요`/`[EX-DEAD]`로 오판하거나, 병합 후 `3Lv → 3Lv` 역방향/순환 호출이 뒤늦게 발견됨 |
| **5** | **Gate·DB 검증 간섭** | 중간 | 개별 브랜치 `PASS`라도 병합 후 중복 쿼리·순환 참조·`registry` 불일치 가능. 공용 DB를 함께 쓰면 `OracleJavaDiffTest`·시드 데이터·시퀀스 간섭 발생 *(각자 로컬 Docker 사용 시 무관)* |
| **6** | **`.wave` / `history/INDEX.md` 기반 `WARN_RERUN` 혼선** | 낮음 | `.wave`는 `.gitignore` 대상이라 개인 간 충돌은 없으나, 타인이 병합한 `history/INDEX.md` 때문에 내 실행이 `RERUN`으로 오인될 수 있음 |

---

## 3. 중첩(Overlap) 유형별 리스크

- **유형 A — 패키지는 분리, 공통 테이블·유틸 프로시저만 중첩**
  - 예: A=`PKG_ORDER`, B=`PKG_SETTLEMENT`, 공용=`TB_CUST`, `TB_AUDIT_LOG`, `PKG_COMMON_UTIL`
  - 공용 `1Lv`/`2Lv`를 먼저 고정(`main` 선병합)하면 병렬화 가능
- **유형 B — 동일 프로시저 자체가 중복 할당**
  - 예: A와 B 모두 `PKG_ORDER.PROC_CANCEL_ORDER` 수정 대상
  - **동시 수정 절대 금지.** 반드시 단일 담당자(Owner)를 지정하고, 나머지 작업자는 *호출(소비)만* 수행해야 함

---

## 4. N명 동시 작업 시 권장 운영안 (5단계)

1. **Wave 0(전체 분석)은 1회 선행·기준선 고정**
   - 모든 패키지를 한 번에 분석해 `state/call_tree.md`, `Call Depth`, `3Lv` 계층표, `CT-*`/`DBF-*` ID를 확정(`main` 반영)한 뒤 각자 브랜치 분기
2. **공용 계층(`1Lv` Mapper/DTO + 공용 `2Lv`) 선병합**
   - 중첩되는 `~ReadMapper`/`~CudMapper`, `DTO`, `PKG_COMMON_UTIL`을 전담자 1명이 먼저 `main`에 병합 → N명은 **읽기 전용 재사용**만 수행
3. **프로시저별 단일 Owner 지정 + 요청 큐 분리**
   - 중첩 프로시저는 1명만 구현 소유권을 보유 (`state/call_tree.md`에 `Owner` 컬럼 추가 권장)
   - 누락 쿼리는 `state/mapper_requests.md` 단일 파일 대신 개별 파일(`state/requests/REQ-<도메인>-<개발자>-<순번>.md`)로 추가해 Git 충돌 제거 → Mapper 전담자가 일괄 반영
4. **ID 규칙 & 파생 파일 충돌 완화**
   - 순차 정수 ID(`RG-028`) 대신 도메인/AS-IS 키 접두사(예: `RG-ORDER_MST-01`, `REQ-ORD-001`) 사용
   - `history/`는 개별 로그 `.md`만 각 브랜치에서 추가하고, `history/INDEX.md`·`history/*.html`·`state/*.html`은 `main` 병합 후(또는 CI에서) 재생성
   - 장기적으로 `state/registry.md`도 도메인별 분할(`state/registry/<domain>.md`) 고려
5. **병합 후 통합 Gate(Integration Gate) 필수 수행**
   - 브랜치별 개별 `PASS`와 별개로, `main` 병합 시마다 아래 전체 검증을 실행:
     - 정적 검사: `CALLABLE=0`, Oracle 9i 비호환 SQL `0`, 단일 `~Mapper=0`, Read/CUD 태그 혼입 `0`, 순환 참조 `0`, `registry`↔실제 디스크 일치
     - 테스트: `./mvnw test -Plocal` + 실DB `OracleJavaDiffTest`

---

## 5. 담당자별 Wave 분리 실행 모델 (무충돌 · 속도 개선 설계)

핵심은 **패키지(파일) 단위가 아니라 `공유 기반(수평) → 도메인 수직 슬라이스(병렬) → 통합 Gate(합류)` 구조(T자형/다이아몬드 모델)로 Wave를 쪼개는 것**입니다.

```mermaid
flowchart LR
    P0["Phase 0: 전체 Wave 0 (1명)<br/>call_tree · Depth · Owner 확정"]
    P1["Phase 1: Shared 선행 (1명)<br/>Fan-in≥2 테이블(1Lv/DTO)<br/>+ 공용 2Lv 유틸 + 계약 스텁"]
    P2A["Phase 2: Dev A (수직 병렬)<br/>전용 1Lv → 2Lv → 3Lv → 4Lv"]
    P2B["Phase 2: Dev B (수직 병렬)<br/>전용 1Lv → 2Lv → 3Lv → 4Lv"]
    P2C["Phase 2: Dev C (수직 병렬)<br/>전용 1Lv → 2Lv → 3Lv → 4Lv"]
    P3["Phase 3: 통합 Gate (1명/CI)<br/>INDEX/HTML 재생성 · 정적검사<br/>전체 테스트 · 실DB Diff"]

    P0 --> P1
    P1 --> P2A
    P1 --> P2B
    P1 --> P2C
    P2A --> P3
    P2B --> P3
    P2C --> P3
```

### 5.1 단계별 역할 및 병렬도

| 단계 | 병렬도 | 담당 범위 | 핵심 규칙 |
| :--- | :---: | :--- | :--- |
| **Phase 0 (`Wave 0`)** | `1` (선행 필수) | 전체 대상 소스 (`ALL`) | 전체 Call Tree, `Call Depth`, `3Lv` 계층표, **`Owner` 배정표**를 `main`에 1회 고정 |
| **Phase 1 (`Wave 1-Shared`)** | `1` *(또는 소수)* | **공유 테이블**(`~ReadMapper`/`~CudMapper`, `DTO`, `1Lv`) + **공유 `2Lv` 유틸/함수** | Fan-in ≥ 2인 대상을 먼저 `main`에 병합 → 이후 N명은 **읽기 전용 재사용** |
| **Phase 2 (`Wave 1-Local → 2 → 3`)** | **`N` (최대 병렬)** | **도메인별 전용 수직 슬라이스** (전용 `1Lv` ~ `4Lv` + 단위 테스트) | 자기 `Owner` 범위만 수정. 타 도메인/공유 객체는 **호출만** 허용 |
| **Phase 3 (`Integration Gate`)** | `1` / CI | `main` 통합본 전체 | `state/*.html`·`history/INDEX.md` 재생성, 전체 정적 스캔, `./mvnw test`, 실DB Diff |

> **속도 극대화 기법 — `계약 우선(Stub-First)` 병렬화:**  
> Phase 1 구현이 100% 끝날 때까지 N명이 대기하지 않도록, **공유 `1Lv`/`2Lv` 메서드 시그니처와 DTO(`*Cond`/`*Req`/`*Res`)만 Day 1에 선커밋**하면, 나머지 N명은 Phase 2를 즉시 시작해 **Mockito 단위 테스트**로 끝까지 진행할 수 있습니다.

### 5.2 중첩 0건을 만드는 4단계 분할 기준

1. **Fan-in(참조 도메인 수)으로 `Shared` vs `전용` 강제 분리**
   - **참조 도메인 수 ≥ 2** 인 테이블·시퀀스·`2Lv` 함수/유틸 → **무조건 `Shared Owner` 1명 전담**
   - **참조 도메인 수 = 1** 인 테이블·`2Lv`·`3Lv`·`4Lv` → 해당 도메인 담당자 **단독 소유**
2. **강한 결합(도메인 간 `3Lv` 호출 밀집 구간)은 한 사람에게 묶기**
   - `A`와 `B`가 같은 `3Lv` 그룹을 주고받는 경우(순환 후보 포함) 억지로 쪼개지 않고 **단일 Owner로 통합**
3. **담당자별은 `Wave 1→2→3`을 끊지 말고 End-to-End로 완주**
   - 모든 사람이 Gate 1·2마다 동기화 대기하면 가장 느린 사람에게 전체 속도가 묶임
   - Phase 1 공유 계층만 확정되면, Phase 2에서는 각자 자기 도메인 `1Lv 전용 → 2Lv → 3Lv → 4Lv` + 단위 테스트를 독립 완주
4. **현재 샘플(`docs/sample/`) 적용 예시**
   - **`Shared` (선행 1명):** `TB_CUST`, `TB_ITEM`, `TB_AUDIT_LOG`, `TB_INV_HIST`, `FN_CALC_VAT`, `FN_GET_CUST_GRADE_NAME`, `FN_FORMAT_ORDER_NO`, `PKG_COMMON_UTIL` *(Fan-in 최상위)* + `OrderMstSelect` 조회 계약 *(정산에서도 읽는 경우)*
   - **`Dev A` (`inventory`):** `PKG_INVENTORY` 전용 로직·테스트
   - **`Dev B` (`order`):** `TB_ORDER_MST`, `TB_ORDER_DTL` 전용 로직 + `Order` `2Lv`·`3Lv`·`4Lv`(`PlaceOrder`, `CancelOrder`)
   - **`Dev C` (`settlement`):** `TB_SETTLE_MST` + `Settlement` `2Lv`·`3Lv`·`4Lv`(`RunDailySettleBatch`)

### 5.3 작업공간·파일 충돌 0건 규칙

- **브랜치/워크트리 분리:** `feat/mig-shared`, `feat/mig-order`, `feat/mig-settlement` (각자 로컬 `.wave` 및 로컬 Docker DB 사용)
- **`.wave` 범위 지정 (최소 변경안):** `.wave`의 `지시사항:`에 한 줄로 소유 범위 고정
  - 예: `Owner=dev-order, Allow=order (TB_ORDER_MST, TB_ORDER_DTL, PKG_ORDER). Shared/타 도메인은 Read-Only`
- **파일 충돌 차단:**
  - 누락 쿼리 요청: 단일 `state/mapper_requests.md` 대신 `state/requests/REQ-<domain>-<seq>.md` 개별 파일로 PR 등록
  - 실행 이력: `history/YYYYMMDD_HHMMSS_<stage>_<owner>.md` 개별 파일만 커밋 *(병렬 접미사 규칙 활용)*
  - **파생 파일 커밋 금지:** `state/*.html`, `history/*.html`, `history/INDEX.md`는 개인 브랜치에서 수정하지 않고 `main` 병합 시(Phase 3/CI) 1회만 자동 재생성

### 5.4 속도 개선 효과 비교

| 방식 | 병렬 효율 | 충돌/재작업 | 체감 속도 |
| :--- | :---: | :---: | :--- |
| **단일 작업자 순차** | 낮음 (1x) | 0 | 기준선 |
| **패키지별 나이브 N명 병렬** | 중간 | 매우 높음 (중복/Git 충돌) | 오히려 **느려질 위험** |
| **T자형 슬라이스 + 계약 스텁 (권장)** | Phase 2의 75~85% 구간 `N배` 병렬 | 거의 0 | **`2~3배+` 개선** *(공유 비중이 낮을수록 N배 근접)* |

### 5.5 피해야 할 안티패턴 3가지

1. **임의로 공유 테이블/유틸을 자기 브랜치에서 선구현** → 통합 시 시그니처 중복 확정. 무조건 `state/requests/`로 위임
2. **담당자마다 자기 패키지만 넣고 `Wave 0`를 개별 재실행** → `CT-*` ID·`Call Depth`·`[EX-DEAD]` 판정 불일치
3. **도메인 간 Gate 1·2 동기화 장벽을 매 단계마다 강제** → 가장 느린 1명 때문에 나머지 N-1명이 계속 대기

---

## 6. 적용 체크리스트 (향후 보완 후보)

- [ ] [AGENTS.md](../AGENTS.md)에 멀티 작업자 규칙(단일 Owner, 도메인 접두사 ID, 통합 Gate) 추가 여부 결정
- [ ] `state/call_tree.md`에 `Owner` 컬럼 추가 여부 결정
- [ ] `state/mapper_requests.md` 단일 파일 → `state/requests/` 개별 파일 큐 전환 여부 결정
- [ ] `history/INDEX.md`, `state/*.html`, `history/*.html` 병합 후 재생성(또는 CI 자동화) 정책 확정
- [ ] 공용 DB vs 개인별 로컬 Docker(`oracle-local-db`) 테스트 원칙 확정
