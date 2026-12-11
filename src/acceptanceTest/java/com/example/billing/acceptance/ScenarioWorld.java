package com.example.billing.acceptance;

import io.cucumber.spring.ScenarioScope;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

/**
 * State one scenario shares between step classes: HTTP access to the service, the last response and the entities
 * the scenario created, addressed by role (current subscription, initial invoice, last applied plan change).
 */
@Component
@ScenarioScope
public class ScenarioWorld {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Value("${local.server.port}")
    private int port;

    private final Map<String, String> accountIds = new HashMap<>();
    private final Map<String, JsonNode> createdAccounts = new HashMap<>();
    private final Map<String, String> firstGrantIds = new HashMap<>();
    private final Map<String, String> firstChangeIds = new HashMap<>();
    private String lastGrantKey;
    private String lastChangeKey;
    private int lastStatus;
    private JsonNode lastJson = MissingNode.getInstance();
    private String subscriptionId;
    private JsonNode subscriptionCreated = MissingNode.getInstance();
    private JsonNode lastChange = MissingNode.getInstance();
    private JsonNode lastClose = MissingNode.getInstance();

    JsonNode post(String path, String body) {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return send(request);
    }

    JsonNode get(String path) {
        return send(HttpRequest.newBuilder(uri(path)).GET().build());
    }

    /** Credit journal of an organization read through GET /api/accounts/{accountId}/credits. */
    List<JsonNode> journal(String client) {
        JsonNode entries = get("/api/accounts/" + accountId(client) + "/credits");
        if (lastStatus != 200) {
            throw new AssertionError("credit journal answered " + lastStatus);
        }
        return elements(entries);
    }

    int status() {
        return lastStatus;
    }

    JsonNode json() {
        return lastJson;
    }

    void rememberAccount(String externalRef, JsonNode created) {
        accountIds.put(externalRef, created.get("id").asString());
        createdAccounts.put(externalRef, created);
    }

    /** Id of an account created in the scenario by its external code; any other value is used as the id itself. */
    String accountId(String externalRef) {
        return accountIds.getOrDefault(externalRef, externalRef);
    }

    JsonNode createdAccount(String externalRef) {
        return createdAccounts.get(externalRef);
    }

    void rememberSubscription(JsonNode created) {
        subscriptionCreated = created;
        subscriptionId = created.get("subscription").get("id").asString();
    }

    String subscriptionId() {
        return subscriptionId;
    }

    JsonNode subscriptionCreated() {
        return subscriptionCreated;
    }

    String initialInvoiceId() {
        return subscriptionCreated.get("initialInvoice").get("id").asString();
    }

    void grantSent(String key, JsonNode response, int status) {
        lastGrantKey = key;
        if (status == 201) {
            firstGrantIds.putIfAbsent(key, response.get("id").asString());
        }
    }

    String lastGrantKey() {
        return lastGrantKey;
    }

    String firstGrantId(String key) {
        return firstGrantIds.get(key);
    }

    void changeSent(String key, JsonNode response, int status) {
        lastChangeKey = key;
        if (status == 201) {
            lastChange = response;
            firstChangeIds.putIfAbsent(key, response.get("id").asString());
        }
    }

    String lastChangeKey() {
        return lastChangeKey;
    }

    String firstChangeId(String key) {
        return firstChangeIds.get(key);
    }

    JsonNode lastChange() {
        return lastChange;
    }

    String prorationInvoiceId() {
        return text(lastChange.path("prorationInvoiceId"));
    }

    void rememberClose(JsonNode closed) {
        lastClose = closed;
    }

    JsonNode lastClose() {
        return lastClose;
    }

    /** Replaces the role placeholders {счёт}, {смена} and {подписка} with the ids of this scenario's entities. */
    String resolve(String template, String invoiceId) {
        return template.replace("{счёт}", invoiceId)
                .replace("{смена}", text(lastChange.path("id")))
                .replace("{подписка}", String.valueOf(subscriptionId));
    }

    /** Text of a JSON value; JSON null and an absent value read as "null". */
    static String text(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? "null" : node.asString();
    }

    /** Values listed in an Examples cell separated by ", "; an empty cell is an empty list. */
    static List<String> list(String cell) {
        return cell.isEmpty() ? List.of() : Arrays.asList(cell.split(", ", -1));
    }

    static List<JsonNode> elements(JsonNode array) {
        List<JsonNode> items = new ArrayList<>();
        array.forEach(items::add);
        return items;
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private JsonNode send(HttpRequest request) {
        try {
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            lastStatus = response.statusCode();
            lastJson = parse(response.body());
            return lastJson;
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("request to the service failed", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("request to the service was interrupted", ex);
        }
    }

    private static JsonNode parse(String body) {
        try {
            return body.isBlank() ? MissingNode.getInstance() : JSON.readTree(body);
        } catch (JacksonException ex) {
            return MissingNode.getInstance();
        }
    }
}
