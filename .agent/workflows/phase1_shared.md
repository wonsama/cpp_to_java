# Workflow: Phase 1 — 1차 변환 (`1Lv`, `2Lv`) + Gate 1

- **투입 Agent:** `02_core_mapper_lv1` (테이블별 병렬), `03_leaf_logic_lv2` (프로시저별 병렬), `06_reviewer_verifier` (Gate 1)
- **사전 조건:** Phase 0 완료 (`state/call_tree.md`, `state/registry.md` 초기화 완료)

## 실행 단계
1. **`02_core_mapper_lv1` (선행/병렬 — 테이블 단위):**
   - `state/call_tree.md`의 Main Table 기준으로 **`~ReadMapper.java/.xml` + `~CudMapper.java/.xml` 2종 물리 분리**, 역할 기반 DTO(`*Cond/*Req/*Res`), `1Lv(~Select/~Update)` 구현 *(단일 `~Mapper` 생성 금지)*
   - 접두사(`selectOne*`, `selectList*`, `selectCount*`, `insert*`, `update*`, `delete*`, `merge*`) 및 `jdbcType` 준수
   - 생성된 시그니처와 DTO를 `state/registry.md`에 즉시 등록
2. **`03_leaf_logic_lv2` (병렬 — Leaf 프로시저 단위):**
   - `state/registry.md`를 선조회하고 기존 `1Lv` 재사용
   - 내부 호출이 없는 Leaf 프로시저/함수를 `2Lv(~Procedure/~Function)`로 전환
   - 누락된 쿼리는 XML 직접 수정 대신 `state/mapper_requests.md`에 요청 등록
3. **`02_core_mapper_lv1` (요청 처리):**
   - `state/mapper_requests.md`의 미처리(`OPEN`) 항목 구현 후 `DONE` 갱신 및 `state/registry.md` 반영
4. **Gate 1 — `06_reviewer_verifier`:**
   - `statementType="CALLABLE"` **0건** 확인
   - `2Lv`의 `Mapper` 직접 호출 및 타 `2Lv` 이상 호출 **0건** 확인
   - 네이밍 규칙, `@LegacyRef`, `jdbcType`, `state/registry.md` 동기화 확인
   - `state/review_report.md`에 `PASS` / `FAIL` 기록 (`FAIL` 시 해당 Agent로 반려 후 재검증)

## 완료 조건 (Phase 2 진입 게이트)
- [ ] `state/mapper_requests.md` 내 Phase 1 `OPEN` 항목 **0건**
- [ ] `state/review_report.md` Gate 1 결과 **`PASS`**
- [ ] `history/works/YYYYMMDD_HHMMSS_phase1_shared.md` / `phase1_review.md` 및 동명 `.html` 리포트 (KST) 아카이브 생성 및 `history/INDEX.md` 갱신 (시크릿 제외)
- [ ] `python3 scripts/render_docs_html.py --check` 통과 (`state/*.html` 최신 동기화)
