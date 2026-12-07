package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Steps for the service clock, organization status and balance in responses, refusals and audit events.
 */
public class AccountAuditSteps {

    private final ScenarioWorld world;
    private final MutableClock clock;

    public AccountAuditSteps(ScenarioWorld world, Clock clock) {
        this.world = world;
        this.clock = (MutableClock) clock;
    }

    @Дано("текущее время сервиса {string}")
    public void serviceTime(String instant) {
        clock.set(Instant.parse(instant));
    }

    @Дано("время сервиса сдвинуто на {int} час")
    public void serviceTimeMoved(int hours) {
        clock.advance(Duration.ofHours(hours));
    }

    @Дано("клиент {string} приостановлен")
    public void suspended(String client) {
        world.post("/api/accounts/" + world.accountId(client) + "/suspend", "");
        assertEquals(200, world.status());
    }

    @Дано("клиент {string} активирован")
    public void activated(String client) {
        world.post("/api/accounts/" + world.accountId(client) + "/activate", "");
        assertEquals(200, world.status());
    }

    @Когда("клиента {string} приостанавливают")
    public void suspend(String client) {
        world.post("/api/accounts/" + world.accountId(client) + "/suspend", "");
    }

    @Когда("клиента {string} активируют")
    public void activate(String client) {
        world.post("/api/accounts/" + world.accountId(client) + "/activate", "");
    }

    @Когда("клиента {string} читают")
    public void read(String client) {
        world.get("/api/accounts/" + world.accountId(client));
    }

    @Тогда("в ответе создания клиента {string} баланс {string}")
    public void createdBalance(String client, String balance) {
        assertEquals(balance, world.createdAccount(client).path("creditBalance").asString());
    }

    @Тогда("в ответе с клиентом статус {string} и баланс {string}")
    public void accountInResponse(String status, String balance) {
        assertEquals(200, world.status());
        assertEquals(status, world.json().path("status").asString());
        assertEquals(balance, world.json().path("creditBalance").asString());
    }

    @Тогда("у клиента {string} счетов {int}")
    public void invoiceCount(String client, int count) {
        world.get("/api/accounts/" + world.accountId(client) + "/invoices");
        assertEquals(200, world.status());
        assertEquals(count, world.json().size());
    }

    @Тогда("запрос отклонён с кодом {int}, ошибкой {string} и подробностью {string}")
    public void refused(int status, String error, String detail) {
        assertEquals(status, world.status());
        assertEquals(error, world.json().path("error").asString());
        assertEquals(detail, world.json().path("detail").asString());
    }

    @Тогда("запрос отклонён с кодом {int}, ошибкой {string} и идентификатором клиента {string} в подробности")
    public void refusedForAccount(int status, String error, String client) {
        refused(status, error, world.accountId(client));
    }

    @Тогда("события аудита клиента {string}: {string}")
    public void accountEventTypes(String client, String types) {
        List<JsonNode> events = events("ACCOUNT", world.accountId(client));
        assertEquals(ScenarioWorld.list(types), events.stream().map(e -> e.path("eventType").asString()).toList());
    }

    @Тогда("события аудита текущей подписки: {string}")
    public void subscriptionEventTypes(String types) {
        List<JsonNode> events = events("SUBSCRIPTION", world.subscriptionId());
        assertEquals(ScenarioWorld.list(types), events.stream().map(e -> e.path("eventType").asString()).toList());
    }

    @Тогда("последнее событие аудита клиента {string}:")
    public void lastAccountEvent(String client, DataTable table) {
        assertLastEvent(events("ACCOUNT", world.accountId(client)), table);
    }

    @Тогда("^последнее событие аудита клиента \"([^\"]*)\", где \\{смена\\} — смена из ответа:$")
    public void lastAccountEventOfChange(String client, DataTable table) {
        assertLastEvent(events("ACCOUNT", world.accountId(client)), table);
    }

    @Тогда("^события аудита клиента \"([^\"]*)\" по порядку, где \\{счёт\\} — стартовый счёт:$")
    public void accountEvents(String client, DataTable table) {
        assertEvents(events("ACCOUNT", world.accountId(client)), table, world.initialInvoiceId());
    }

    @Тогда("события аудита стартового счёта по порядку:")
    public void initialInvoiceEvents(DataTable table) {
        assertEvents(events("INVOICE", world.initialInvoiceId()), table, world.initialInvoiceId());
    }

    @Тогда("события аудита счёта пересчёта по порядку:")
    public void prorationInvoiceEvents(DataTable table) {
        assertEvents(events("INVOICE", world.prorationInvoiceId()), table, world.prorationInvoiceId());
    }

    @Тогда("события аудита текущей подписки по порядку:")
    public void subscriptionEvents(DataTable table) {
        assertEvents(events("SUBSCRIPTION", world.subscriptionId()), table, "");
    }

    private void assertLastEvent(List<JsonNode> events, DataTable table) {
        Map<String, String> row = table.asMaps().get(0);
        JsonNode last = events.get(events.size() - 1);
        assertEquals(row.get("событие"), last.path("eventType").asString());
        assertEquals(world.resolve(row.get("данные"), ""), last.path("payload").asString());
    }

    private void assertEvents(List<JsonNode> events, DataTable table, String invoiceId) {
        List<Map<String, String>> rows = table.asMaps();
        assertEquals(rows.size(), events.size());
        for (int i = 0; i < rows.size(); i++) {
            assertEquals(rows.get(i).get("событие"), events.get(i).path("eventType").asString());
            assertEquals(world.resolve(rows.get(i).get("данные"), invoiceId), events.get(i).path("payload").asString());
        }
    }

    private List<JsonNode> events(String entityType, String entityId) {
        world.get("/api/audit-events?entityType=" + entityType + "&entityId=" + entityId);
        assertEquals(200, world.status());
        return ScenarioWorld.elements(world.json());
    }
}
