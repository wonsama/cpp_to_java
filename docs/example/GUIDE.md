# GUIDE.md — 6-Agent 전환 단계별 실행 및 재수행 가이드

이 문서는 `state/`의 SSOT 문서와 `.agent/` 워크플로를 바탕으로 **각 단계(Phase 0 ~ Gate 3)를 손쉽게 실행·재수행**하기 위한 복붙용 프롬프트 및 운영 매뉴얼입니다.

> **자동 아카이브 원칙:** 이 가이드의 프롬프트 또는 일반 프롬프트로 전환/검증 작업을 수행할 때마다 반드시 **`history/works/YYYYMMDD_HHMMSS_<stage>.md`** *(KST 기준)* 로그와 동일 이름 `.html` 리포트를 생성하고, [history/INDEX.md](../../history/INDEX.md)에 한 줄 요약을 추가합니다. (비밀번호·토큰 등 `.env` 민감 정보는 기록 금지)
>
> **`phase` 스킬 연동 (자동 연쇄 실행):** 루트 `.phase` 파일(`.gitignore` 대상)에 `.phase.example`*(Phase 0 동일)* 또는 `docs/example/phase.{0..3,1.review..3.review}.example` 템플릿을 복사해 경로만 조정한 뒤 `/phase`를 호출하면, 규격 검증(`.agent/skills/phase/scripts/validate_phase.py`) → 컨텍스트 자동 추론 → **최초 1회 재수행 확인** → 실행 → `history/` 아카이브(`.md` + `.html`) → `.phase` 다음 단계 자동 갱신 후 **대기 없이 `phase3_review`까지 즉시 자동 연쇄** 수행합니다. *(어느 Phase/Review에서 시작해도 동일 적용, 단일 실행은 `"이번 단계만 실행"` 명시)*
>
> **이슈 중단 원칙:** 규격 오류, Gate `FAIL`/`BLOCKED`, 빌드·테스트·Diff 실패, HTML `--check` 실패 등 차단 이슈 발생 시 **무한 재수정 없이 즉시 중단**하고 리포트(`history/` 및 Gate 시 `state/review_report.md`)를 작성하며 `.phase`는 실패한 현재 단계로 유지합니다. *(조치 후 `/phase`로 재개)*

---

## 1. 사전 실행 체크리스트

```bash
# 0) 원클릭 환경 사전 진단 (/env-check 스킬, 읽기 전용)
python3 .agent/skills/env-check/scripts/check_env.py              # 기본 (Phase 0~2 / 오프라인 테스트)
# python3 .agent/skills/env-check/scripts/check_env.py --mode full  # Gate 3 / 실DB Diff 전 엄격 점검

# 1) JDK 11 활성화 (현재 세션)
export JAVA_HOME="$(/usr/libexec/java_home -v 11)"
java -version

# 2) 로컬 Docker Oracle 상태 및 KST 확인 (필요 시)
docker compose ps
docker exec oracle-local-db date

# 3) 기준선 컴파일/단위 테스트 확인
./mvnw test -Plocal
```

- [ ] 입력 소스 경로 확정 (`docs/sample/` 또는 실제 Oracle PL/SQL 경로)
- [ ] 블라인드 테스트 시 **`docs/sample/archived/` 열람 금지** 여부 확인
- [ ] `AGENTS.md` §7의 기술 스택·컨벤션(`Oracle 9i` SQL 제약, `jdbcType`, `Ora*Exception`) 숙지

---

## 2. 공통 실행 변수표 (최소 2개만 직접 입력)

사용자가 지정해야 할 변수는 **대상 경로**와 **제외 경로** 2개뿐입니다. 나머지 정보는 `.agent/skills/phase/scripts/validate_phase.py` 및 Agent가 자동으로 판별합니다.

| 변수 | 의미 | 예시 (현재 샘플 블라인드 모드) | 예시 (실운영 이관) |
| :--- | :--- | :--- | :--- |
| `{INPUT_DIR}` | **대상 경로** *(분석/전환할 소스 폴더)* | `docs/sample/` | `legacy/oracle/` |
| `{EXCLUDE_DIR}` | **제외 경로** *(열람 금지 폴더, 없으면 `none`)* | `docs/sample/archived/` | `none` |

> **자동 판별 항목 (사용자 입력 불필요):**
> - **입력 모드 (`DML-Only` / `Partial` / `Full`):** `{INPUT_DIR}` 내 DDL(`.sql` `CREATE TABLE/SEQUENCE`), `.pks`, C++ 파일 존재 여부로 자동 감지
> - **실행 유형 (`NEW` / `RERUN` / `PARTIAL` / `FIX`) 및 이전 이력:** `history/INDEX.md`와 `state/call_tree.md` §8 `SHA-256` 스냅샷으로 자동 감지
> - **프로파일 (`local` / `oracle9i`):** 기본값 `local` 자동 적용 *(원격지 전환 시에만 `SPRING_PROFILES_ACTIVE=oracle9i` 환경변수 지정)*
> - **대상 범위:** 기본값 전체(`ALL`) + `SHA-256` 변경 감지 *(특정 패키지만 제한하고 싶을 때만 `지시사항:`에 한 줄 기재)*

---

## 3. 단계별 실행 프롬프트 템플릿

### Phase 0 — AS-IS 분석 및 라벨링 (`01_analyzer_labeler`)
```text
[Phase 0 실행]
- Agent: 01_analyzer_labeler
- Input Dir: {INPUT_DIR}
- Exclude Dir: {EXCLUDE_DIR}

지시사항:
1. .agent/workflows/phase0_analyze.md 및 AGENTS.md를 따라 분석을 수행하세요.
2. {EXCLUDE_DIR}는 절대 열람하거나 참조하지 마세요.
3. 입력 모드(DML-Only/Partial/Full)를 자동 판별하고, DML-Only인 경우 테이블·컬럼·타입·PK 후보는 DML 단서로 역추론하되 확정 불가 항목은 `확인 필요 (DDL 미제공 / 외부 호출 여부 미확정)`으로 표시하고 미호출 항목을 곧바로 [EX-DEAD]로 단정하지 마세요.
4. 재수행 시 state/call_tree.md §8 스냅샷(SHA-256)으로 신규/변경/유지/미존재를 구분해 기존 ID·상태·registry.md(§2/§3)를 보존 병합하고 호출 그래프·요약 집계는 전체 재계산하세요. (Java/XML 코드 작성 금지)
5. 작업 완료 후 history/works/YYYYMMDD_HHMMSS_phase0_analyze.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요. (시크릿 기록 금지)
```

---

### Phase 1 — `1Lv` (Mapper/XML/DTO/Select·Update) + `2Lv` (Leaf) 병렬 전환
```text
[Phase 1 실행]
- Agents: 02_core_mapper_lv1, 03_leaf_logic_lv2 (병렬)
- Input Dir: {INPUT_DIR}
- Exclude Dir: {EXCLUDE_DIR}

지시사항:
1. .agent/workflows/phase1_shared.md, AGENTS.md(Oracle 9i SQL 제약, jdbcType, ~Select/~Update)를 준수하세요.
2. {EXCLUDE_DIR}는 절대 열람하거나 참조하지 마세요.
3. 02_core_mapper_lv1: Main Table 기준 ~ReadMapper/~CudMapper(Java+XML 2종 분리)/DTO(*Cond/*Req/*Res)/1Lv(~Select→Read, ~Update→Cud) 구현 및 state/registry.md 즉시 갱신. DDL 미제공 추론 필드는 @LegacyNote("[DDL-INFERRED] ...") 표기.
4. 03_leaf_logic_lv2: state/registry.md 선조회 후 1Lv만 호출하는 Leaf 2Lv(~Procedure/~Function) 구현. 누락 쿼리는 XML 직접 수정 대신 state/mapper_requests.md에 등록.
5. 02_core_mapper_lv1이 state/mapper_requests.md의 OPEN 항목을 일괄 반영하고 DONE 및 registry.md 동기화.
6. 작업 완료 후 history/works/YYYYMMDD_HHMMSS_phase1_shared.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요. (시크릿 기록 금지)
```

---

### Gate 1 — Phase 1 품질 게이트 (`06_reviewer_verifier`)
```text
[Phase 1 검증]
- Agent: 06_reviewer_verifier

지시사항:
1. src/main/ 프로덕션 코드는 직접 수정하지 마세요.
2. statementType="CALLABLE" 0건, Oracle 9i 비호환 SQL 0건, 단일 ~Mapper 0건 및 Read/CUD 태그 혼입 0건, 2Lv→Mapper 및 2Lv→2Lv+ 0건, 네이밍·@LegacyRef·jdbcType·[EX-*]/[DDL-INFERRED], registry.md 동기화, mapper_requests.md OPEN 0건을 검사하세요.
3. ./mvnw test-compile 및 단위 테스트 결과를 포함해 state/review_report.md에 PASS/FAIL(반려 시 파일:라인 + 담당 Agent) 기록하세요.
4. 작업 완료 후 history/works/YYYYMMDD_HHMMSS_phase1_review.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요.
```

---

### Phase 2 — `3Lv` Facade 구성 (`04_facade_lv3`)
```text
[Phase 2 실행]
- Agents: 04_facade_lv3 (Call Depth 오름차순 병렬) + 필요 시 02_core_mapper_lv1

지시사항:
1. Gate 1 PASS 여부를 먼저 확인하세요. (.agent/workflows/phase2_slice.md 준수)
2. Call Depth 단방향 규칙 하에 3Lv(~Facade)를 구현하고, IN/OUT 겸용 파라미터는 입력 DTO/반환 객체로 분리하세요.
3. [EX-TX] (PRAGMA AUTONOMOUS_TRANSACTION)는 self-invocation 없이 별도 Spring Bean의 @Transactional(propagation = Propagation.REQUIRES_NEW)로 분리하세요.
4. 누락 쿼리는 state/mapper_requests.md에 등록하고 02_core_mapper_lv1이 반영하도록 위임하세요.
5. 작업 완료 후 history/works/YYYYMMDD_HHMMSS_phase2_slice.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요.
```

---

### Gate 2 — Phase 2 품질 게이트 (`06_reviewer_verifier`)
```text
[Phase 2 검증]
- Agent: 06_reviewer_verifier

지시사항:
1. src/main/ 직접 수정 금지.
2. 3Lv 간 순환 참조 0건(단방향 Depth 준수), 3Lv→Mapper 및 3Lv→4Lv 0건, [EX-TX] 별도 빈 REQUIRES_NEW 분리, @LegacyRef/[EX-*] 누락 0건, Oracle 9i 호환성, mapper_requests.md OPEN 0건을 검증하세요.
3. 결과를 state/review_report.md에 PASS/FAIL로 기록하고 history/works/YYYYMMDD_HHMMSS_phase2_review.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요.
```

---

### Phase 3 — `4Lv` Orchestrator 구성 (`05_orchestrator_lv4`)
```text
[Phase 3 실행]
- Agents: 05_orchestrator_lv4 (단일/소수 정예) + 필요 시 02_core_mapper_lv1

지시사항:
1. Gate 2 PASS 여부를 먼저 확인하세요. (.agent/workflows/phase3_integrate.md 준수)
2. 4Lv(~Orchestrator)를 구현하고 최종 @Transactional 경계와 롤백/예외(Ora*Exception) 전파 정책을 선언하세요.
3. 4Lv 간 상호 호출 및 Mapper 직접 호출을 금지하고, 입출력 규격을 AS-IS 진입점과 호환되게 유지하세요.
4. 작업 완료 후 history/works/YYYYMMDD_HHMMSS_phase3_integrate.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요.
```

---

### Gate 3 — 최종 품질 게이트 & Diff 검증 (`06_reviewer_verifier`)
```text
[Phase 3 최종 검증]
- Agent: 06_reviewer_verifier

지시사항:
1. 전체 계층 CALLABLE 0건, Oracle 9i 비호환 SQL 0건, 4Lv 상호 호출 0건, 전 계층 단방향 규칙 최종 확인.
2. src/test/에 동일 입력 기준 AS-IS Oracle 프로시저 vs TO-BE Java Service 결과 비교(Diff) 테스트를 작성·실행하세요. (DB 미연결 시 BLOCKED 사유 명시)
3. 결과를 state/review_report.md에 최종 PASS/FAIL로 기록하고 history/works/YYYYMMDD_HHMMSS_phase3_review.md 및 .html 리포트 (KST)를 생성하고 history/INDEX.md를 갱신하세요.
```

---

## 4. 재수행(Re-run) 시나리오별 가이드

| 시나리오 | 권장 절차 |
| :--- | :--- |
| **전체 초기화 재수행** | 기존 `history/`는 보존하고 `state/{call_tree,registry,mapper_requests,review_report}.md` 및 전환 대상 `src/main/java/dev/wonsama/{dto,mapper,service}/`, `src/main/resources/mapper/`를 정리한 뒤 Phase 0부터 재실행 |
| **Phase 0 혼합 재수행 (기존 + 신규)** | 신규 파일만 `{INPUT_DIR}`에 추가 후 `/phase` 실행 → `SHA-256` 스냅샷으로 `신규/변경/유지/미존재` 자동 판별, 기존 `CT-*`/`DBF-*`/`UC-*` ID·상태 및 `state/registry.md` §2/§3 보존 병합, **그래프·요약 집계는 전체 재계산** |
| **특정 패키지/계층 부분 재수행** | `.phase` `지시사항:`에 `"PKG_ORDER 대상만 수행"`처럼 한 줄 추가해 실행 → 직후 해당 Gate 재검증 |
| **Gate `FAIL` 반려 수정 후 재검증** | `state/review_report.md` 수정 지시서 항목만 담당 Agent에 위임해 수정 → 동일 Gate 재실행 (자동으로 `FIX` 판별) |
| **블라인드 vs `archived/` 정답 비교** | Phase 0(또는 Phase 3) 완료 후 별도 검증 프롬프트로 `state/call_tree.md` / 추론 DTO 타입을 `docs/sample/archived/` 원본과 비교해 `history/works/YYYYMMDD_HHMMSS_compare_archived.{md,html}`에 기록 |

---

## 5. 빠른 정적 검사 & 테스트 명령

```bash
# CALLABLE 0건 검사
grep -rn 'statementType\s*=\s*"CALLABLE"' src/ || echo "CALLABLE 0건 확인"

# Oracle 9i 비호환 SQL 간이 정적 스캔
grep -rniE 'FETCH\s+FIRST|OFFSET\s+.*\s+ROWS|LISTAGG|REGEXP_(LIKE|REPLACE|SUBSTR|INSTR)' src/main/resources/mapper/ || echo "Oracle 9i 비호환 키워드 0건"

# SSOT / history 문서(.md -> .html) 자동 동기화 및 검증 (수동 HTML 작성 금지)
python3 scripts/render_docs_html.py && python3 scripts/render_history_html.py
python3 scripts/render_docs_html.py --check && python3 scripts/render_history_html.py --check

# 단위 테스트 (기본 local 프로파일)
export JAVA_HOME="$(/usr/libexec/java_home -v 11)"
./mvnw test -Plocal

# 원격지 Oracle 9i 프로파일 실행 예시 (고급 옵션)
# SPRING_PROFILES_ACTIVE=oracle9i ./mvnw clean package -Poracle9i -DskipTests

# 로컬 Docker Oracle 접속 스모크 테스트
set -a && source .env && set +a
RUN_DB_SMOKE_TEST=true ./mvnw test -Plocal -Dtest=OracleSmokeTest
```

---

## 6. `history/` 아카이브 파일명 규칙

- **기본:** `history/works/YYYYMMDD_HHMMSS_<stage>.md` + 동일 이름 **`history/works/YYYYMMDD_HHMMSS_<stage>.html`** 리포트 *(한국 시간 KST 기준, 외부 CDN 없는 단일 HTML)*
  - 예: `20261225_143538_phase0_analyze.md`, `20261225_143538_phase0_analyze.html`
- **동일 초 병렬 실행 충돌 방지:** `history/works/YYYYMMDD_HHMMSS_<stage>_<agent>.md`
- **템플릿:** [history/_template.md](../../history/_template.md)
- **누적 인덱스:** [history/INDEX.md](../../history/INDEX.md)
