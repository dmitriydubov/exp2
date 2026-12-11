package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.cucumber.java.ru.Тогда;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Checks of plan change quotes, applied changes, their history and refusals naming the subscription or an invoice.
 */
public class PlanChangeCheckSteps {

    private final ScenarioWorld world;

    public PlanChangeCheckSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Тогда("ответ смены имеет код {int}")
    public void answered(int status) {
        assertEquals(status, world.status());
    }

    @Тогда("ответ смены имеет код {int} и признак повтора {string}")
    public void answeredWithReplay(int status, String replayed) {
        assertEquals(status, world.status());
        assertEquals(replayed, ScenarioWorld.text(world.json().path("replayed")));
    }

    @Тогда("ответ смены имеет код {int}, признак повтора {string} и идентификатор первой смены с этим ключом")
    public void replayed(int status, String replayed) {
        answeredWithReplay(status, replayed);
        assertEquals(world.firstChangeId(world.lastChangeKey()), world.json().path("id").asString());
    }

    @Тогда("в ответе смены текущая подписка, тариф {string} -> {string}, места {int} -> {int}, дата смены {string} и конец периода {string}")
    public void change(String fromPlan, String toPlan, int fromSeats, int toSeats, String effectiveDate, String periodEnd) {
        JsonNode change = world.json();
        assertEquals(world.subscriptionId(), change.path("subscriptionId").asString());
        assertEquals(List.of(fromPlan, toPlan, String.valueOf(fromSeats), String.valueOf(toSeats), effectiveDate, periodEnd),
                List.of(change.path("fromPlanCode").asString(), change.path("toPlanCode").asString(),
                        String.valueOf(change.path("fromSeats").asInt()), String.valueOf(change.path("toSeats").asInt()),
                        change.path("effectiveDate").asString(), change.path("periodEnd").asString()));
    }

    @Тогда("в ответе смены дней в периоде {int}, осталось {int}, неиспользованное время {string}, остаток периода по новому тарифу {string} и разница {string}")
    public void proration(int totalDays, int remainingDays, String unused, String charge, String net) {
        JsonNode change = world.json();
        assertEquals(List.of(String.valueOf(totalDays), String.valueOf(remainingDays), unused, charge, net),
                List.of(String.valueOf(change.path("totalDays").asLong()), String.valueOf(change.path("remainingDays").asLong()),
                        change.path("unusedCredit").asString(), change.path("proratedCharge").asString(),
                        change.path("netAmount").asString()));
    }

    @Тогда("в ответе смены списание кредита {string}, зачисление кредита {string} и к оплате {string}")
    public void settlement(String applied, String added, String due) {
        JsonNode change = world.json();
        assertEquals(List.of(applied, added, due), List.of(change.path("creditApplied").asString(),
                change.path("creditAdded").asString(), change.path("amountDue").asString()));
    }

    @Тогда("в ответе смены нет счёта пересчёта")
    public void noProrationInvoice() {
        assertTrue(world.json().has("prorationInvoiceId"));
        assertEquals("null", ScenarioWorld.text(world.json().path("prorationInvoiceId")));
    }

    @Тогда("в ответе смены дата смены {string} и осталось дней {int}")
    public void effectiveDate(String date, int remainingDays) {
        assertEquals(date, world.json().path("effectiveDate").asString());
        assertEquals(remainingDays, world.json().path("remainingDays").asLong());
    }

    @Тогда("в ответе смены ключ {string}")
    public void key(String key) {
        assertEquals(key, world.json().path("idempotencyKey").asString());
    }

    @Тогда("история смен текущей подписки пуста")
    public void emptyHistory() {
        assertEquals(0, history().size());
    }

    @Тогда("в истории смен текущей подписки записей: {int}")
    public void historySize(int size) {
        assertEquals(size, history().size());
    }

    @Тогда("история смен в ответе по порядку, все с признаком повтора false: ключи {string}, тарифы {string}, разницы {string}, применены {string}")
    public void historyInResponse(String keys, String plans, String nets, String appliedAt) {
        assertEquals(200, world.status());
        List<JsonNode> changes = ScenarioWorld.elements(world.json());
        assertEquals(ScenarioWorld.list(keys), changes.stream().map(c -> c.path("idempotencyKey").asString()).toList());
        assertEquals(ScenarioWorld.list(plans), changes.stream().map(c -> c.path("toPlanCode").asString()).toList());
        assertEquals(ScenarioWorld.list(nets), changes.stream().map(c -> c.path("netAmount").asString()).toList());
        assertEquals(ScenarioWorld.list(appliedAt), changes.stream().map(c -> c.path("appliedAt").asString()).toList());
        changes.forEach(c -> assertEquals("false", ScenarioWorld.text(c.path("replayed"))));
    }

    @Тогда("запрос отклонён с кодом {int}, ошибкой {string} и идентификатором текущей подписки в подробности")
    public void refusedForSubscription(int status, String error) {
        assertRefused(status, error, world.subscriptionId());
    }

    @Тогда("запрос отклонён с кодом {int}, ошибкой {string} и идентификатором стартового счёта в подробности")
    public void refusedForInitialInvoice(int status, String error) {
        assertRefused(status, error, world.initialInvoiceId());
    }

    @Тогда("запрос отклонён с кодом {int}, ошибкой {string} и идентификатором счёта пересчёта в подробности")
    public void refusedForProrationInvoice(int status, String error) {
        assertRefused(status, error, world.prorationInvoiceId());
    }

    private void assertRefused(int status, String error, String detail) {
        assertEquals(status, world.status());
        assertEquals(error, world.json().path("error").asString());
        assertEquals(detail, world.json().path("detail").asString());
    }

    private List<JsonNode> history() {
        JsonNode changes = world.get("/api/subscriptions/" + world.subscriptionId() + "/plan-changes");
        assertEquals(200, world.status());
        return ScenarioWorld.elements(changes);
    }
}
