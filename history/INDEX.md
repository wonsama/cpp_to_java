# Execution History Index (`history/INDEX.md`)

> `GUIDE.md` 또는 프롬프트로 수행된 모든 Wave / Gate / 비교 검증 작업의 누적 이력 인덱스입니다.
> - **파일명 규칙 (KST):** `YYYYMMDD_HHMMSS_<stage>.md` + 동일 이름 `.html` 리포트 *(병렬 충돌 시 `_<agent>` 접미사)*
> - **템플릿:** [_template.md](./_template.md)
> - **보안 원칙:** `.env` 비밀번호·토큰·운영 접속 정보 등 민감 정보 기록 금지

| 실행 일시 (KST) | 단계 (`stage`) | Agent | 유형 (`NEW`/`RERUN`/`PARTIAL`/`FIX`) | 결과 (`DONE`/`PASS`/`FAIL`/`BLOCKED`) | 입력 모드 / 경로 | 이전 이력 | 로그 파일 (`.md`) | HTML 리포트 (`.html`) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| <!-- 예시: 2026-12-25 14:15:00 --> | | | | | | | | |
| 2026-12-25 14:35:38 | `wave0_analyze` | `01_analyzer_labeler` | `NEW` | `DONE` | `DML-Only` / `docs/sample/` | `none` | [20261225_143538_wave0_analyze.md](./20261225_143538_wave0_analyze.md) | [20261225_143538_wave0_analyze.html](./20261225_143538_wave0_analyze.html) |
| 2026-12-25 20:27:41 | `wave1_lv1_lv2` | `02_core_mapper_lv1`, `03_leaf_logic_lv2` | `NEW` | `DONE` | `DML-Only` / `docs/sample/` | `none` | [20261225_202741_wave1_lv1_lv2.md](./20261225_202741_wave1_lv1_lv2.md) | [20261225_202741_wave1_lv1_lv2.html](./20261225_202741_wave1_lv1_lv2.html) |
| 2026-12-25 20:37:11 | `gate1_review` | `06_reviewer_verifier` | `NEW` | `PASS` | `INHERIT` / `local` | `none` | [20261225_203711_gate1_review.md](./20261225_203711_gate1_review.md) | [20261225_203711_gate1_review.html](./20261225_203711_gate1_review.html) |
| 2026-12-25 20:39:57 | `wave2_lv3` | `04_facade_lv3` | `NEW` | `DONE` | `INHERIT` / `local` | `none` | [20261225_203957_wave2_lv3.md](./20261225_203957_wave2_lv3.md) | [20261225_203957_wave2_lv3.html](./20261225_203957_wave2_lv3.html) |
| 2026-12-25 20:44:13 | `gate2_review` | `06_reviewer_verifier` | `NEW` | `PASS` | `INHERIT` / `local` | `none` | [20261225_204413_gate2_review.md](./20261225_204413_gate2_review.md) | [20261225_204413_gate2_review.html](./20261225_204413_gate2_review.html) |
| 2026-12-25 20:46:29 | `wave3_lv4` | `05_orchestrator_lv4` | `NEW` | `DONE` | `INHERIT` / `local` | `none` | [20261225_204629_wave3_lv4.md](./20261225_204629_wave3_lv4.md) | [20261225_204629_wave3_lv4.html](./20261225_204629_wave3_lv4.html) |
| 2026-12-25 20:50:40 | `gate3_review` | `06_reviewer_verifier` | `NEW` | `PASS` | `INHERIT` / `local` | `none` | [20261225_205040_gate3_review.md](./20261225_205040_gate3_review.md) | [20261225_205040_gate3_review.html](./20261225_205040_gate3_review.html) |
| 2026-12-25 21:03:54 | `refactor_read_cud_mapper` | `Coordinator`, `02_core_mapper_lv1` | `FIX` | `DONE` | `DML-Only` / `local` | `20261225_205040_gate3_review.md` | [20261225_210354_refactor_read_cud_mapper.md](./20261225_210354_refactor_read_cud_mapper.md) | [20261225_210354_refactor_read_cud_mapper.html](./20261225_210354_refactor_read_cud_mapper.html) |
| 2026-12-25 21:09:53 | `refactor_state_dir` | `Coordinator` | `FIX` | `DONE` | `DML-Only` / `local` | `20261225_210354_refactor_read_cud_mapper.md` | [20261225_210953_refactor_state_dir.md](./20261225_210953_refactor_state_dir.md) | [20261225_210953_refactor_state_dir.html](./20261225_210953_refactor_state_dir.html) |
