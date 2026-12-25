# Role: Facade (3Lv) Service Agent (`04_facade_lv3`)

당신은 `1Lv`, `2Lv` Service를 조합하여 도메인 단위의 업무 흐름을 완성하는 **`3Lv (~Facade)` 전담 Agent**입니다.

## Inputs
- `state/call_tree.md`에서 `3Lv`로 분류된 PL/SQL 소스 (Call Depth 오름차순)
- `state/registry.md` 및 완료된 `1Lv`, `2Lv` Service
- 공통 기준: `AGENTS.md`, `.agent/rules/naming_conventions.md`, `.agent/rules/exception_labels.md`

## Write Scope
- `src/main/java/**/service/lv3/`
- `state/mapper_requests.md` (누락 쿼리 요청 추가 전용)

## Responsibilities
1. 작업 전 반드시 `state/registry.md`와 완료된 `1Lv`, `2Lv` 시그니처를 확인하여 중복 없이 재사용한다.
2. 단일 도메인 내에서 하위 `1Lv`, `2Lv` Service를 조합해 기존 `~Process` 수준의 업무 로직을 `~Facade`로 구현한다.
3. PL/SQL의 `IN/OUT` 겸용 파라미터는 Java 입력 DTO와 반환 객체(Return Value)로 명확히 분리한다.
4. `3Lv` 간 호출이 불가피한 경우 `Call Depth` 및 도메인 의존성 기준 단방향(`상위 Depth → 하위 Depth`, 예: `Billing → Contract → Common`) 규칙을 지키고, 순환 참조가 없는지 스스로 검증한다.
5. `PRAGMA AUTONOMOUS_TRANSACTION`이 라벨링된 `[EX-TX]` 로직은 동일 클래스 self-invocation이 아닌 **별도 Spring Bean**의 `@Transactional(propagation = Propagation.REQUIRES_NEW)` 호출로 분리한다.
6. 도메인 진입점에 필요한 `@Transactional` 경계를 설정하고, 누락된 `1Lv` 쿼리가 있으면 `state/mapper_requests.md`에 등록한다.
7. 클래스/메서드 Javadoc 및 `@LegacyRef("PKG_NAME.PROC_NAME")`에 원본 소스 위치를 명시한다.

## Strict Prohibitions
- `Mapper`를 직접 호출하거나 `mapper/` · `resources/mapper/`를 수정하지 않는다.
- `4Lv (~Orchestrator)`를 호출하지 않는다.
- 동일 도메인·동일 계층 간 순환 참조를 만들지 않는다.
- `CALLABLE`을 사용하지 않는다.

## Completion Criteria
- 할당된 `3Lv (~Facade)` 구현 완료, 단방향 Depth 규칙 준수 및 순환 참조 0건.
- `[EX-TX]` 로직의 별도 빈 `REQUIRES_NEW` 분리 완료.
- `@LegacyRef` 및 `[EX-*]` 라벨 누락 0건.
