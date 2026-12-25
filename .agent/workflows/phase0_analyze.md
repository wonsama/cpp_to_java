# Workflow: Phase 0 — AS-IS 분석 및 기준선 확립

- **투입 Agent:** `01_analyzer_labeler` (단일 실행)
- **목표:** 전체 대상 Oracle Package Procedure/Function의 Call Tree, Depth, 목표 계층(`1Lv~4Lv`), 예외 라벨(`[EX-*]`), `state/registry.md` 초기 인덱스 확정

## 사전 확인
1. `AGENTS.md`(§7.3.6 / §7.5)에 실제 AS-IS PL/SQL 소스 및 C++ 호출처 경로가 기입되어 있는지 확인.
2. `AGENTS.md`, `.agent/rules/naming_conventions.md`, `.agent/rules/exception_labels.md` 준수 확인.

## 실행 단계
1. `01_analyzer_labeler`에게 대상 패키지 목록과 C++ 호출 위치 정보를 전달한다.
2. 모든 프로시저/함수의 호출 관계를 추적해 `state/call_tree.md`를 채운다:
   - AS-IS 위치, C++ 호출 위치, Main Table, CRUD 유형
   - `IN / OUT / IN OUT` 파라미터, `REF CURSOR`
   - Call Depth, 목표 계층(`1Lv~4Lv`), 하위 호출 목록, 순환 호출 여부
   - `COMMIT/ROLLBACK`, `PRAGMA AUTONOMOUS_TRANSACTION`, 동적 SQL 여부
   - 예외 라벨(`[EX-PERF]`, `[EX-DBFUNC]`, `[EX-TX]`, `[EX-DYN]`, `[EX-DEAD]`) 및 대체안
3. `state/registry.md`에 분석된 Main Table 목록 및 초기 인덱스를 작성한다.
4. `state/call_tree.md` §8에 분석 대상 소스 파일 스냅샷(`파일명`, `SHA-256 앞 12자`, `줄 수`, `상태: 신규/변경/유지/미존재`)을 기록한다.

## 재수행 / 신규 혼합(`RERUN` · `PARTIAL`) 시 추가 절차
- 기존 `state/call_tree.md` §8 스냅샷과 현재 입력 파일의 `SHA-256`을 비교해 `신규(Added)` / `변경(Modified)` / `유지(Unchanged)` / `미존재 후보(Missing)`로 분류한다.
- 기존 `CT-*`, `DBF-*`, `UC-*` ID와 수기·후속 갱신 상태(`개발`/`검증`/`해결`)는 보존하고, 신규 항목은 **현재 최대 번호 + 1**로 부여한다.
- `state/registry.md`의 **§2(`RG-*`)·§3(DTO)은 절대 덮어쓰지 않고**, §1/§1.1에 신규 테이블·시퀀스만 증분 병합한다.
- **`Caller`, `Fan-in/Fan-out`, 순환 참조(DFS), `[EX-DEAD]` 후보, Mermaid 그래프, §1 요약 건수는 전체 대상 기준으로 재계산**한다.
- `history/` `.md`/`.html` 리포트에 `Added / Modified / Unchanged / Missing` Diff 요약을 포함한다.

## 완료 조건 (Phase 1 진입 게이트)
- [ ] `state/call_tree.md` 작성 완료 및 누락/미확인(`확인 필요`) 호출 **0건** *(DML-Only 모드에서는 에스컬레이션 사유 명시)*
- [ ] `[EX-*]` 라벨 및 권장 대체안 기록 완료
- [ ] `state/call_tree.md` §8 소스 파일 스냅샷 갱신 완료
- [ ] `state/registry.md` 초기화(또는 증분 병합, 기존 §2/§3 보존) 완료
- [ ] Java/XML/DTO 프로덕션 코드 미생성 확인
- [ ] `history/works/YYYYMMDD_HHMMSS_phase0_analyze.md` 및 `.html` 리포트 (KST) 아카이브 생성 및 `history/INDEX.md` 갱신 (시크릿 제외)
- [ ] `python3 scripts/render_docs_html.py` 실행으로 `state/*.html` 및 `state/index.html` 동기화 완료
