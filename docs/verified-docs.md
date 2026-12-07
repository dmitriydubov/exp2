# Реестр проверенных фактов документации (`subscription-billing`)

Проверяется скриптом `python3 gauntlet/tools/docs_registry.py --verify docs/verified-docs.md --gauntlet-info <info> --dependencies <deps>`.
Координатор пополняет этот реестр при приёмке карточек 4.2 с шага 1 серии.

| version_key | topic | claim | source | quote | verified_date |
|---|---|---|---|---|---|
| `org.springframework:spring-jdbc=7.0.8` | `JdbcClient` API | Интерфейс `JdbcClient` предоставляет точку входа `sql(String)` и фабрики поверх `DataSource` и `NamedParameterJdbcOperations` | `spring-jdbc-7.0.8.jar` (`javap org.springframework.jdbc.core.simple.JdbcClient`) | `public abstract org.springframework.jdbc.core.simple.JdbcClient$StatementSpec sql(java.lang.String);` | 2026-12-07 |
| `org.springframework:spring-tx=7.0.8` | `@Transactional` | Аннотация `org.springframework.transaction.annotation.Transactional` задаёт `propagation()`, `isolation()`, `readOnly()` и `rollbackFor()` | `spring-tx-7.0.8.jar` (`javap org.springframework.transaction.annotation.Transactional`) | `public interface org.springframework.transaction.annotation.Transactional extends java.lang.annotation.Annotation` | 2026-12-07 |
| `com.h2database:h2=2.4.240` | Режим совместимости PostgreSQL | Движок H2 2.4.240 содержит режим совместимости `ModeEnum.PostgreSQL` (`MODE=PostgreSQL` в JDBC URL) | `h2-2.4.240.jar` (`javap org.h2.engine.Mode$ModeEnum`) | `public static final org.h2.engine.Mode$ModeEnum PostgreSQL;` | 2026-12-07 |
