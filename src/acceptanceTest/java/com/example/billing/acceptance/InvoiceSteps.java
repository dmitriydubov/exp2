package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Steps on the initial invoice of the current subscription and the PRORATION invoice of the last applied plan change.
 */
public class InvoiceSteps {

    private final ScenarioWorld world;

    public InvoiceSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Дано("стартовый счёт текущей подписки оплачен")
    public void initialPaid() {
        world.post("/api/invoices/" + world.initialInvoiceId() + "/pay", "");
        assertEquals(200, world.status());
    }

    @Дано("стартовый счёт аннулирован")
    public void initialVoided() {
        world.post("/api/invoices/" + world.initialInvoiceId() + "/void", "");
        assertEquals(200, world.status());
    }

    @Когда("стартовый счёт аннулируют")
    public void voidInitial() {
        world.post("/api/invoices/" + world.initialInvoiceId() + "/void", "");
    }

    @Когда("стартовый счёт оплачивают")
    public void payInitial() {
        world.post("/api/invoices/" + world.initialInvoiceId() + "/pay", "");
    }

    @Дано("счёт пересчёта оплачен")
    public void prorationPaid() {
        world.post("/api/invoices/" + world.prorationInvoiceId() + "/pay", "");
        assertEquals(200, world.status());
    }

    @Когда("счёт пересчёта аннулируют")
    public void voidProration() {
        world.post("/api/invoices/" + world.prorationInvoiceId() + "/void", "");
    }

    @Тогда("ответ по счёту имеет код {int}, статус {string}, зачёт {string} и итог {string}")
    public void invoiceAnswered(int status, String invoiceStatus, String credit, String total) {
        assertEquals(status, world.status());
        assertEquals(invoiceStatus, world.json().path("status").asString());
        assertEquals(credit, world.json().path("creditApplied").asString());
        assertEquals(total, world.json().path("total").asString());
    }

    @Тогда("время оплаты в ответе по счёту {string}")
    public void paidAtInResponse(String paidAt) {
        assertEquals(paidAt, ScenarioWorld.text(world.json().path("paidAt")));
    }

    @Тогда("стартовый счёт выпущен на сумму {string} с зачётом {string}, итогом {string}, статусом {string} и временем оплаты {string}")
    public void initialIssued(String subtotal, String credit, String total, String status, String paidAt) {
        JsonNode invoice = world.subscriptionCreated().path("initialInvoice");
        assertEquals(subtotal, invoice.path("subtotal").asString());
        assertEquals(credit, invoice.path("creditApplied").asString());
        assertEquals(total, invoice.path("total").asString());
        assertEquals(status, invoice.path("status").asString());
        assertEquals(paidAt, ScenarioWorld.text(invoice.path("paidAt")));
    }

    @Тогда("стартовый счёт при чтении и в списке счетов клиента {string} имеет зачёт {string}, итог {string} и статус {string}")
    public void initialStored(String client, String credit, String total, String status) {
        JsonNode read = world.get("/api/invoices/" + world.initialInvoiceId());
        assertEquals(200, world.status());
        JsonNode listed = ScenarioWorld.elements(world.get("/api/accounts/" + world.accountId(client) + "/invoices"))
                .stream()
                .filter(i -> i.path("id").asString().equals(world.initialInvoiceId()))
                .findFirst()
                .orElseThrow();
        for (JsonNode invoice : List.of(read, listed)) {
            assertEquals(credit, invoice.path("creditApplied").asString());
            assertEquals(total, invoice.path("total").asString());
            assertEquals(status, invoice.path("status").asString());
        }
    }

    @Тогда("каждая запись {string} журнала клиента {string} ссылается на стартовый счёт, равна его зачёту и имеет причину {string}")
    public void entriesOfInitial(String type, String client, String reason) {
        assertEntriesOf(type, client, world.initialInvoiceId(), reason);
    }

    @Тогда("каждая запись {string} журнала клиента {string} ссылается на счёт пересчёта, равна его зачёту и имеет причину {string}")
    public void entriesOfProration(String type, String client, String reason) {
        assertEntriesOf(type, client, world.prorationInvoiceId(), reason);
    }

    @Тогда("счёт пересчёта при чтении: вид {string}, период с {string} по {string}, подытог {string}, зачёт {string}, итог {string}, статус {string}, выпущен {string}, оплачен {string}")
    public void prorationStored(String kind, String start, String end, String subtotal, String credit, String total,
                                String status, String issuedAt, String paidAt) {
        JsonNode invoice = world.get("/api/invoices/" + world.prorationInvoiceId());
        assertEquals(200, world.status());
        List<String> actual = List.of(invoice.path("kind").asString(), invoice.path("periodStart").asString(),
                invoice.path("periodEnd").asString(), invoice.path("subtotal").asString(),
                invoice.path("creditApplied").asString(), invoice.path("total").asString(),
                invoice.path("status").asString(), invoice.path("issuedAt").asString(),
                ScenarioWorld.text(invoice.path("paidAt")));
        assertEquals(List.of(kind, start, end, subtotal, credit, total, status, issuedAt, paidAt), actual);
    }

    @Тогда("счёт пересчёта при чтении выпущен {string}")
    public void prorationIssuedAt(String issuedAt) {
        JsonNode invoice = world.get("/api/invoices/" + world.prorationInvoiceId());
        assertEquals(200, world.status());
        assertEquals(issuedAt, invoice.path("issuedAt").asString());
    }

    @Тогда("строки счёта пересчёта по порядку:")
    public void prorationLines(DataTable table) {
        JsonNode invoice = world.get("/api/invoices/" + world.prorationInvoiceId());
        assertEquals(200, world.status());
        assertLines(table.asMaps(), ScenarioWorld.elements(invoice.path("lines")));
    }

    static void assertLines(List<Map<String, String>> rows, List<JsonNode> lines) {
        assertEquals(rows.size(), lines.size());
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            JsonNode line = lines.get(i);
            assertEquals(row.get("тип"), line.path("type").asString());
            assertEquals(row.get("описание"), line.path("description").asString());
            assertEquals(Long.parseLong(row.get("количество")), line.path("quantity").asLong());
            assertEquals(row.get("цена"), line.path("unitPrice").asString());
            assertEquals(row.get("сумма"), line.path("amount").asString());
        }
    }

    private void assertEntriesOf(String type, String client, String invoiceId, String reason) {
        String credit = world.get("/api/invoices/" + invoiceId).path("creditApplied").asString();
        List<JsonNode> entries = world.journal(client).stream()
                .filter(e -> e.path("type").asString().equals(type))
                .toList();
        for (JsonNode entry : entries) {
            assertEquals(invoiceId, entry.path("referenceId").asString());
            assertEquals(credit, entry.path("amount").asString());
            assertEquals(world.resolve(reason, invoiceId), entry.path("reason").asString());
        }
    }
}
