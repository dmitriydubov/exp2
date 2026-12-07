# Инструкция по настройке `exp2` (`subscription-billing`)

## 1. Облачное окружение Claude Code

- Режим сессии задач: охраняемое окружение `Default`, `Accept edits`, без `GAUNTLET_GUARD=off`.
- Сеть (`Network access` → `Custom`, с включённой галкой `Also include default list of common package managers`):
  `docs.spring.io`, `docs.oracle.com`, `docs.gradle.org`, `docs.junit.org`, `javadoc.io`, `h2database.com`,
  `raw.githubusercontent.com`, `pitest.org`, `www.archunit.org`, `checkstyle.org`, `docs.pmd-code.org`, `www.jacoco.org`,
  `cucumber.io`, `code.claude.com`.
- Контейнеры для базовой сборки не требуются: реляционное хранилище работает на встроенной H2 в режиме PostgreSQL
  (`spring.datasource.url` в `src/main/resources/application.properties`), поэтому `./gradlew gauntlet` проходит в
  облачной VM без запуска `dockerd`.

## 2. Проверка установки на старте сессии

- Первая строка `SessionStart`: `guard: on; stop hook: on`.
- Быстрый гейт: `python3 -B "$(git rev-parse --show-toplevel)/gauntlet/hooks/stop_gate.py" --run-logged gauntletFast`.
- Полный контрольный прогон базы: `./gradlew gauntlet -Pgauntlet.scope=all`.

## 3. Состояние базы (`scan`)

- Сборка: одна корневая сборка Gradle 8.14.3, Java 21, Spring Boot 4.0.7, JUnit 6.0.3, Cucumber 8.0.1.
- Пакеты `com.example.billing`: `domain`, `application`, `adapter.persistence`, `adapter.web`, `config`.
- Нарушений лимитов размера, антипаттернов, архитектуры, CRAP, дублей, мутаций PIT и Gherkin на базовой ревизии нет:
  предварительные шаги гигиены и рефакторинга не требуются, серия готова к поведенческим задачам.

## 4. Известные особенности проекта

- Окончания строк зафиксированы в `.gitattributes` (`LF`).
- В `domain` и `adapter.web` все `record` несут пустое тело `{}`, а вычисления вынесены в `final`-классы, чтобы
  переопределение байткода PIT (`redefineClasses`) не порождало `RUN_ERROR`.
- Приёмка (`src/acceptanceTest/`) очищает таблицы H2 в `@Before` (`AcceptanceStateHook`), поэтому последовательные
  сценарии в одном JVM (`gherkinMutantsRun`) изолированы.
- Эксплуатационные таблицы (`README.md`, `docs/operations.md`) проверяются `python3 gauntlet/tools/prose_check.py`:
  в них не должно быть упоминаний `gauntlet`, ролей, веток, PR и других следов вне рабочего контура. Файлы координатора
  (`docs/gauntlet-*`, `docs/verified-docs.md`, `docs/precheck/**`) сессия шага не редактирует.
