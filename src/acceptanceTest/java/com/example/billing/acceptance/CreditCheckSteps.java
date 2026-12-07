package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Checks of credit grant responses, organization balances and the credit journal.
 */
public class CreditCheckSteps {

    private final ScenarioWorld world;

    public CreditCheckSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Тогда("ответ начисления имеет код {int} и признак повтора {string}")
    public void grantAnswered(int status, String replayed) {
        assertEquals(status, world.status());
        assertEquals(replayed, ScenarioWorld.text(world.json().path("replayed")));
    }

    @Тогда("ответ начисления имеет код {int}, признак повтора {string} и идентификатор первого начисления с этим ключом")
    public void grantReplayed(int status, String replayed) {
        grantAnswered(status, replayed);
        assertEquals(world.firstGrantId(world.lastGrantKey()), world.json().path("id").asString());
    }

    @Тогда("запись кредита в ответе: тип {string}, сумма {string}, остаток {string}, причина {string}, без ссылки, клиент {string}")
    public void entryInResponse(String type, String amount, String balanceAfter, String reason, String client) {
        JsonNode entry = world.json();
        assertEquals(type, entry.path("type").asString());
        assertEquals(amount, entry.path("amount").asString());
        assertEquals(balanceAfter, entry.path("balanceAfter").asString());
        assertEquals(reason, entry.path("reason").asString());
        assertEquals("null", ScenarioWorld.text(entry.path("referenceId")));
        assertEquals(world.accountId(client), entry.path("accountId").asString());
    }

    @Тогда("время записи кредита в ответе {string}")
    public void entryTime(String createdAt) {
        assertEquals(createdAt, world.json().path("createdAt").asString());
    }

    @Тогда("баланс клиента {string} равен {string}")
    public void balance(String client, String expected) {
        world.get("/api/accounts/" + world.accountId(client));
        assertEquals(200, world.status());
        assertEquals(expected, world.json().path("creditBalance").asString());
    }

    @Тогда("журнал кредитов клиента {string}: типы {string}, остатки {string}")
    public void journal(String client, String types, String balances) {
        List<JsonNode> entries = journalOf(client);
        assertEquals(ScenarioWorld.list(types), entries.stream().map(e -> e.path("type").asString()).toList());
        assertEquals(ScenarioWorld.list(balances), entries.stream().map(e -> e.path("balanceAfter").asString()).toList());
    }

    @Тогда("журнал кредитов клиента {string} пуст")
    public void emptyJournal(String client) {
        assertEquals(List.of(), journalOf(client));
    }

    @Когда("запрашивают журнал кредитов клиента {string}")
    public void requestJournal(String client) {
        world.get("/api/accounts/" + world.accountId(client) + "/credits");
    }

    @Тогда("^журнал кредитов в ответе по порядку, все записи с признаком повтора false, где \\{счёт\\} — стартовый счёт, \\{смена\\} — смена из ответа, \\{подписка\\} — текущая подписка:$")
    public void journalInResponse(DataTable table) {
        assertEquals(200, world.status());
        List<JsonNode> entries = ScenarioWorld.elements(world.json());
        List<Map<String, String>> rows = table.asMaps();
        assertEquals(rows.size(), entries.size());
        for (int i = 0; i < rows.size(); i++) {
            assertEntry(rows.get(i), entries.get(i), world.initialInvoiceId());
            assertEquals("false", ScenarioWorld.text(entries.get(i).path("replayed")));
        }
    }

    @Тогда("^последняя запись журнала кредитов клиента \"([^\"]*)\", где \\{смена\\} — смена из ответа, \\{подписка\\} — текущая подписка:$")
    public void lastJournalEntry(String client, DataTable table) {
        List<JsonNode> entries = journalOf(client);
        assertEntry(table.asMaps().get(0), entries.get(entries.size() - 1), "");
    }

    private void assertEntry(Map<String, String> row, JsonNode entry, String invoiceId) {
        assertEquals(row.get("тип"), entry.path("type").asString());
        assertEquals(row.get("сумма"), entry.path("amount").asString());
        assertEquals(row.get("остаток"), entry.path("balanceAfter").asString());
        String reference = row.get("ссылка") == null ? "null" : world.resolve(row.get("ссылка"), invoiceId);
        assertEquals(reference, ScenarioWorld.text(entry.path("referenceId")));
        assertEquals(world.resolve(row.get("причина"), invoiceId), entry.path("reason").asString());
    }

    private List<JsonNode> journalOf(String client) {
        return world.journal(client);
    }
}
