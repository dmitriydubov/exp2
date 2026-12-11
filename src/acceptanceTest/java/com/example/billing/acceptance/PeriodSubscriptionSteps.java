package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;

/**
 * Steps on period closing, the current subscription's lifecycle and plan deactivation.
 */
public class PeriodSubscriptionSteps {

    private final ScenarioWorld world;

    public PeriodSubscriptionSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Когда("закрывают период текущей подписки")
    public void closePeriod() {
        JsonNode closed = world.post("/api/subscriptions/" + world.subscriptionId() + "/close-period", "");
        if (world.status() == 200) {
            world.rememberClose(closed);
        }
    }

    @Тогда("закрытие периода выпустило счета видов {string} с суммами {string}, зачётом {string}, итогами {string} и статусами {string}")
    public void closingInvoices(String kinds, String subtotals, String credits, String totals, String statuses) {
        assertEquals(200, world.status());
        List<JsonNode> invoices = closingInvoices();
        assertEquals(ScenarioWorld.list(kinds), field(invoices, i -> i.path("kind").asString()));
        assertEquals(ScenarioWorld.list(subtotals), field(invoices, i -> i.path("subtotal").asString()));
        assertEquals(ScenarioWorld.list(credits), field(invoices, i -> i.path("creditApplied").asString()));
        assertEquals(ScenarioWorld.list(totals), field(invoices, i -> i.path("total").asString()));
        assertEquals(ScenarioWorld.list(statuses), field(invoices, i -> i.path("status").asString()));
    }

    @Тогда("счета закрытия выпущены {string}, у оплаченных время оплаты равно времени выпуска, у открытых оно пусто")
    public void closingIssuedAt(String issuedAt) {
        for (JsonNode invoice : closingInvoices()) {
            assertEquals(issuedAt, invoice.path("issuedAt").asString());
            String expectedPaidAt = "PAID".equals(invoice.path("status").asString()) ? issuedAt : "null";
            assertEquals(expectedPaidAt, ScenarioWorld.text(invoice.path("paidAt")));
        }
    }

    @Тогда("записи {string} журнала клиента {string} ссылаются по порядку на счета закрытия с ненулевым зачётом и равны их зачёту")
    public void closingEntries(String type, String client) {
        List<JsonNode> credited = closingInvoices().stream()
                .filter(i -> !"0.00".equals(i.path("creditApplied").asString()))
                .toList();
        List<JsonNode> entries = world.journal(client).stream()
                .filter(e -> e.path("type").asString().equals(type))
                .toList();
        assertEquals(field(credited, i -> i.path("id").asString()), field(entries, e -> e.path("referenceId").asString()));
        assertEquals(field(credited, i -> i.path("creditApplied").asString()), field(entries, e -> e.path("amount").asString()));
    }

    @Тогда("строка счёта перерасхода: описание {string}, количество {int}, цена {string}, сумма {string}")
    public void overageLine(String description, int quantity, String price, String amount) {
        assertLine(world.lastClose().path("overageInvoice"), List.of(description, String.valueOf(quantity), price, amount));
    }

    @Тогда("строка счёта продления: описание {string}, количество {int}, цена {string}, сумма {string}")
    public void renewalLine(String description, int quantity, String price, String amount) {
        assertLine(world.lastClose().path("renewalInvoice"), List.of(description, String.valueOf(quantity), price, amount));
    }

    @Дано("текущая подписка приостановлена")
    public void paused() {
        transition("pause");
    }

    @Дано("текущая подписка возобновлена")
    public void resumed() {
        transition("resume");
    }

    @Дано("текущая подписка отменена")
    public void canceled() {
        transition("cancel");
    }

    @Дано("тариф {string} деактивирован")
    public void planDeactivated(String code) {
        world.post("/api/plans/" + code + "/deactivate", "");
        assertEquals(200, world.status());
    }

    @Тогда("текущая подписка при чтении: тариф {string}, мест {int}, период с {string} по {string}")
    public void subscriptionStored(String plan, int seats, String start, String end) {
        JsonNode sub = world.get("/api/subscriptions/" + world.subscriptionId());
        assertEquals(200, world.status());
        assertEquals(List.of(plan, String.valueOf(seats), start, end), List.of(sub.path("planCode").asString(),
                String.valueOf(sub.path("seats").asInt()), sub.path("periodStart").asString(), sub.path("periodEnd").asString()));
    }

    private void transition(String action) {
        world.post("/api/subscriptions/" + world.subscriptionId() + "/" + action, "");
        assertEquals(200, world.status());
    }

    private List<JsonNode> closingInvoices() {
        List<JsonNode> invoices = new ArrayList<>();
        JsonNode overage = world.lastClose().path("overageInvoice");
        if (!overage.isNull() && !overage.isMissingNode()) {
            invoices.add(overage);
        }
        invoices.add(world.lastClose().path("renewalInvoice"));
        return invoices;
    }

    private static void assertLine(JsonNode invoice, List<String> expected) {
        JsonNode line = invoice.path("lines").path(0);
        assertEquals(expected, List.of(line.path("description").asString(), String.valueOf(line.path("quantity").asLong()),
                line.path("unitPrice").asString(), line.path("amount").asString()));
    }

    private static List<String> field(List<JsonNode> nodes, Function<JsonNode, String> reader) {
        return nodes.stream().map(reader).toList();
    }
}
