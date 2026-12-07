package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import tools.jackson.databind.JsonNode;

/**
 * Step definitions exercising plan and account setup, subscription creation, usage quotas, and invoice calculation over
 * HTTP.
 */
public class BillingAcceptanceSteps {

    private final ScenarioWorld world;

    public BillingAcceptanceSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Дано("зарегистрирован тариф {string} с циклом {string} ценой {string} квотой {long} и тарифом перерасхода {string}")
    public void givenPlan(String code, String cycle, String basePrice, long includedUnits, String overagePrice) {
        String body = "{\"code\":\"" + code + "\",\"name\":\"Plan " + code + "\",\"tier\":\"GROWTH\","
                + "\"cycle\":\"" + cycle + "\",\"basePrice\":\"" + basePrice + "\","
                + "\"includedUnits\":" + includedUnits + ",\"overageUnitPrice\":\"" + overagePrice + "\"}";
        world.post("/api/plans", body);
        assertEquals(201, world.status());
    }

    @Дано("зарегистрирован клиент с внешним кодом {string}")
    public void givenAccount(String externalRef) {
        JsonNode created = world.post("/api/accounts", "{\"externalRef\":\"" + externalRef + "\",\"name\":\"Org " + externalRef + "\"}");
        assertEquals(201, world.status());
        world.rememberAccount(externalRef, created);
    }

    @Когда("клиент {string} оформляет подписку на тариф {string} на {int} мест с даты {string}")
    public void whenCreateSubscription(String externalRef, String planCode, int seats, String startDate) {
        String body = "{\"accountId\":\"" + world.accountId(externalRef) + "\",\"planCode\":\"" + planCode + "\","
                + "\"seats\":" + seats + ",\"startDate\":\"" + startDate + "\"}";
        JsonNode created = world.post("/api/subscriptions", body);
        if (world.status() == 201) {
            world.rememberSubscription(created);
        }
    }

    @Когда("по текущей подписке поступает потребление {long} единиц с ключом {string} и временем {string}")
    public void whenRecordUsage(long units, String idempotencyKey, String recordedAt) {
        String body = "{\"idempotencyKey\":\"" + idempotencyKey + "\",\"metric\":\"API_CALLS\","
                + "\"units\":" + units + ",\"recordedAt\":\"" + recordedAt + "\"}";
        world.post("/api/subscriptions/" + world.subscriptionId() + "/usage", body);
        assertEquals(201, world.status());
    }

    @Тогда("ответ создания подписки имеет код {int} период до {string} и стартовый счёт на сумму {string}")
    public void thenSubscriptionCreated(int expectedStatus, String expectedPeriodEnd, String expectedInvoiceTotal) {
        assertEquals(expectedStatus, world.status());
        assertEquals(expectedPeriodEnd, world.json().get("subscription").get("periodEnd").asString());
        assertEquals(expectedInvoiceTotal, world.json().get("initialInvoice").get("total").asString());
    }

    @Тогда("текущая квота подписки показывает лимит {long} перерасход {long} и оценку {string}")
    public void thenQuotaMatches(long expectedIncluded, long expectedOverage, String expectedAmount) {
        world.get("/api/subscriptions/" + world.subscriptionId() + "/quota");
        assertEquals(200, world.status());
        assertEquals(expectedIncluded, world.json().get("includedUnits").asLong());
        assertEquals(expectedOverage, world.json().get("overageUnits").asLong());
        assertEquals(expectedAmount, world.json().get("estimatedOverage").asString());
    }
}
