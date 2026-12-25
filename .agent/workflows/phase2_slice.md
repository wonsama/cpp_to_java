# Workflow: Phase 2 — 2차 구성 (`3Lv ~Facade`) + Gate 2

- **투입 Agent:** `04_facade_lv3` (도메인/Call Depth 오름차순 병렬), `02_core_mapper_lv1` (추가 쿼리 요청 시), `06_reviewer_verifier` (Gate 2)
- **사전 조건:** Phase 1 Gate 1 **`PASS`**

## 실행 단계
1. Call Depth가 낮은(공통) 도메인부터 순서대로 `04_facade_lv3`를 병렬 실행한다.
2. `state/registry.md`와 완료된 `1Lv`, `2Lv`를 조합해 도메인 단위 `3Lv(~Facade)`를 구현한다.
3. PL/SQL의 `IN/OUT` 겸용 파라미터는 Java 입력 DTO와 Return 객체로 분리한다.
4. `[EX-TX]` (`AUTONOMOUS_TRANSACTION`) 라벨 항목은 별도 Spring Bean의 `@Transactional(propagation = Propagation.REQUIRES_NEW)`로 분리한다.
5. 누락된 `1Lv` 쿼리가 있으면 `state/mapper_requests.md`에 등록하고, `02_core_mapper_lv1`이 처리 후 `state/registry.md`를 갱신한다.
6. **Gate 2 — `06_reviewer_verifier`:**
   - `3Lv` 간 순환 참조 **0건** 확인 (단방향 Depth 준수)
   - 네이밍 규칙 및 `@LegacyRef` / `[EX-*]` / `@LegacyNote` 누락 **0건** 확인
   - `[EX-TX]` 별도 빈 `REQUIRES_NEW` 분리 확인
   - `state/review_report.md`에 `PASS` / `FAIL` 기록

## 완료 조건 (Phase 3 진입 게이트)
- [ ] `state/mapper_requests.md` 내 Phase 2 `OPEN` 항목 **0건**
- [ ] `state/review_report.md` Gate 2 결과 **`PASS`**
- [ ] `history/works/YYYYMMDD_HHMMSS_phase2_slice.md` / `phase2_review.md` 및 동명 `.html` 리포트 (KST) 아카이브 생성 및 `history/INDEX.md` 갱신 (시크릿 제외)
- [ ] `python3 scripts/render_docs_html.py --check` 통과 (`state/*.html` 최신 동기화)
