package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Step definitions exercising subscription creation, usage quotas, and invoice calculation over HTTP.
 */
public class BillingAcceptanceSteps {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Value("${local.server.port}")
    private int port;

    private final Map<String, String> accountIds = new HashMap<>();
    private String lastSubscriptionId;
    private int lastStatus;
    private JsonNode lastJson;

    @Дано("зарегистрирован тариф {string} с циклом {string} ценой {string} квотой {long} и тарифом перерасхода {string}")
    public void givenPlan(String code, String cycle, String basePrice, long includedUnits, String overagePrice) throws Exception {
        String body = "{\"code\":\"" + code + "\",\"name\":\"Plan " + code + "\",\"tier\":\"GROWTH\","
                + "\"cycle\":\"" + cycle + "\",\"basePrice\":\"" + basePrice + "\","
                + "\"includedUnits\":" + includedUnits + ",\"overageUnitPrice\":\"" + overagePrice + "\"}";
        sendPost("/api/plans", body);
        assertEquals(201, lastStatus);
    }

    @Дано("зарегистрирован клиент с внешним кодом {string}")
    public void givenAccount(String externalRef) throws Exception {
        sendPost("/api/accounts", "{\"externalRef\":\"" + externalRef + "\",\"name\":\"Org " + externalRef + "\"}");
        assertEquals(201, lastStatus);
        accountIds.put(externalRef, lastJson.get("id").asString());
    }

    @Когда("клиент {string} оформляет подписку на тариф {string} на {int} мест с даты {string}")
    public void whenCreateSubscription(String externalRef, String planCode, int seats, String startDate) throws Exception {
        String accountId = accountIds.getOrDefault(externalRef, externalRef);
        String body = "{\"accountId\":\"" + accountId + "\",\"planCode\":\"" + planCode + "\","
                + "\"seats\":" + seats + ",\"startDate\":\"" + startDate + "\"}";
        sendPost("/api/subscriptions", body);
        if (lastStatus == 201) {
            lastSubscriptionId = lastJson.get("subscription").get("id").asString();
        }
    }

    @Когда("по текущей подписке поступает потребление {long} единиц с ключом {string} и временем {string}")
    public void whenRecordUsage(long units, String idempotencyKey, String recordedAt) throws Exception {
        String body = "{\"idempotencyKey\":\"" + idempotencyKey + "\",\"metric\":\"API_CALLS\","
                + "\"units\":" + units + ",\"recordedAt\":\"" + recordedAt + "\"}";
        sendPost("/api/subscriptions/" + lastSubscriptionId + "/usage", body);
        assertEquals(201, lastStatus);
    }

    @Тогда("ответ создания подписки имеет код {int} период до {string} и стартовый счёт на сумму {string}")
    public void thenSubscriptionCreated(int expectedStatus, String expectedPeriodEnd, String expectedInvoiceTotal) {
        assertEquals(expectedStatus, lastStatus);
        assertEquals(expectedPeriodEnd, lastJson.get("subscription").get("periodEnd").asString());
        assertEquals(expectedInvoiceTotal, lastJson.get("initialInvoice").get("total").asString());
    }

    @Тогда("текущая квота подписки показывает лимит {long} перерасход {long} и оценку {string}")
    public void thenQuotaMatches(long expectedIncluded, long expectedOverage, String expectedAmount) throws Exception {
        sendGet("/api/subscriptions/" + lastSubscriptionId + "/quota");
        assertEquals(200, lastStatus);
        assertEquals(expectedIncluded, lastJson.get("includedUnits").asLong());
        assertEquals(expectedOverage, lastJson.get("overageUnits").asLong());
        assertEquals(expectedAmount, lastJson.get("estimatedOverage").asString());
    }

    private void sendGet(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        lastStatus = resp.statusCode();
        lastJson = JSON.readTree(resp.body());
    }

    private void sendPost(String path, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        lastStatus = resp.statusCode();
        lastJson = JSON.readTree(resp.body());
    }
}
