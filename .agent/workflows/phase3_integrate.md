# Workflow: Phase 3 — 3차 구성 (`4Lv ~Orchestrator`) + Gate 3

- **투입 Agent:** `05_orchestrator_lv4` (단일 또는 소수 정예), `02_core_mapper_lv1` (추가 쿼리 요청 시), `06_reviewer_verifier` (Gate 3)
- **사전 조건:** Phase 2 Gate 2 **`PASS`**

## 실행 단계
1. C++ 호출 진입점 기준으로 여러 도메인의 `3Lv` 이하 계층을 조합해 `4Lv(~Orchestrator)`를 구현한다.
2. 최종 `@Transactional` 경계와 롤백/예외 전파 정책을 선언한다.
3. C++ 호출부와 호환되는 입출력 규격을 맞춘다.
4. 누락된 `1Lv` 쿼리가 있으면 `state/mapper_requests.md`에 등록하고 `02_core_mapper_lv1`이 처리한다.
5. **Gate 3 — `06_reviewer_verifier`:**
   - `4Lv` 간 상호 호출 **0건** 최종 확인
   - 전체 계층 `statementType="CALLABLE"` **0건** 최종 확인
   - 동일 입력으로 AS-IS Oracle 프로시저 vs TO-BE Java Service 결과를 비교하는 **병행 검증(Diff) 테스트**를 `src/test/`에 작성 및 통과 확인
   - `state/review_report.md`에 최종 `PASS` / `FAIL` 기록
   - `history/works/YYYYMMDD_HHMMSS_phase3_integrate.md` / `phase3_review.md` 및 동명 `.html` 리포트 (KST) 아카이브 생성 및 `history/INDEX.md` 갱신 (시크릿 제외)
   - `python3 scripts/render_docs_html.py --check` 통과 (`state/*.html` 최신 동기화)

## 후속 고도화 (Post-Migration)
- 안정화 완료 후 접두사(`select*` / `insert*`, `update*`, `delete*`, `merge*`) 기준으로 단일 Mapper를 `~ReadMapper` / `~CudMapper`로 물리적 분리.
- `[EX-*]` 라벨 구간 성능 튜닝 및 Spring Batch/집합 연산 리팩토링 진행.
