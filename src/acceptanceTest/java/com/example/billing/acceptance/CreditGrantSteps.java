package com.example.billing.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Steps that grant credit through POST /api/accounts/{accountId}/credits, including raw request bodies.
 */
public class CreditGrantSteps {

    private static final String EMOJI = new String(Character.toChars(0x1F600));
    private static final String ABSENT = "отсутствует";
    private static final String NO_CREDIT = "0.00";

    private final ScenarioWorld world;
    private final Map<String, String> body = new LinkedHashMap<>();

    public CreditGrantSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Когда("клиенту {string} начисляют кредит {string} с ключом {string} и причиной {string}")
    public void grant(String client, String amount, String key, String reason) {
        send(client, key, amount, reason);
    }

    @Дано("клиенту {string} начислен кредит {string} с ключом {string} и причиной {string}")
    public void granted(String client, String amount, String key, String reason) {
        send(client, key, amount, reason);
        assertEquals(201, world.status());
    }

    @Дано("на балансе клиента {string} кредит {string}")
    public void balanceSeeded(String client, String amount) {
        if (NO_CREDIT.equals(amount)) {
            return;
        }
        send(client, "seed-1", amount, "Initial credit");
        assertEquals(201, world.status());
    }

    @Когда("клиенту {string} повторно начисляют кредит {string} с ключом {string} и причиной {string}, дополнив ключ и причину пробелами по краям")
    public void grantPadded(String client, String amount, String key, String reason) {
        send(client, "  " + key + "  ", amount, "  " + reason + "  ");
    }

    @Когда("клиенту {string} начисляют кредит {string} с ключом длиной {int} символов и причиной {string}")
    public void grantWithKeyLength(String client, String amount, int length, String reason) {
        send(client, "k".repeat(length), amount, reason);
    }

    @Когда("клиенту {string} начисляют кредит {string} с ключом длиной {int} + {int} символов и причиной {string}")
    public void grantWithLongerKey(String client, String amount, int length, int extra, String reason) {
        send(client, "k".repeat(length + extra), amount, reason);
    }

    @Когда("клиенту {string} начисляют кредит {string} с ключом {string} и причиной длиной {int} символов, последний из которых эмодзи")
    public void grantWithReasonLength(String client, String amount, String key, int length) {
        send(client, key, amount, "a".repeat(length - 1) + EMOJI);
    }

    @Когда("клиенту {string} начисляют кредит {string} с ключом {string} и причиной длиной {int} + {int} символов, последний из которых эмодзи")
    public void grantWithLongerReason(String client, String amount, String key, int length, int extra) {
        send(client, key, amount, "a".repeat(length + extra - 1) + EMOJI);
    }

    @Когда("клиенту {string} начисляют кредит на {bigdecimal} меньше {string} с ключом {string} и причиной {string}")
    public void grantBelow(String client, BigDecimal step, String amount, String key, String reason) {
        send(client, key, new BigDecimal(amount).subtract(step).toPlainString(), reason);
    }

    @Дано("тело начисления кредита: ключ {string}, сумма {string}, причина {string}")
    public void grantBody(String key, String amount, String reason) {
        body.clear();
        body.put("idempotencyKey", quoted(key));
        body.put("amount", quoted(amount));
        body.put("reason", quoted(reason));
    }

    @Когда("^тело начисления отправляют клиенту \"([^\"]*)\", где поле \"([^\"]*)\" — (.*), а поле \"([^\"]*)\" — (.*)$")
    public void sendBodyWithTwoFields(String client, String field, String value, String otherField, String otherValue) {
        Map<String, String> fields = new LinkedHashMap<>(body);
        override(fields, field, value);
        override(fields, otherField, otherValue);
        world.post(path(client), json(fields));
    }

    @Когда("^тело начисления отправляют клиенту \"([^\"]*)\", где поле \"([^\"]*)\" — ((?:(?!, а поле).)*)$")
    public void sendBodyWithField(String client, String field, String value) {
        Map<String, String> fields = new LinkedHashMap<>(body);
        override(fields, field, value);
        world.post(path(client), json(fields));
    }

    private void send(String client, String key, String amount, String reason) {
        String request = "{\"idempotencyKey\":" + quoted(key) + ",\"amount\":" + quoted(amount)
                + ",\"reason\":" + quoted(reason) + "}";
        JsonNode response = world.post(path(client), request);
        world.grantSent(key.trim(), response, world.status());
    }

    private String path(String client) {
        return "/api/accounts/" + world.accountId(client) + "/credits";
    }

    /** Replaces a field with a raw JSON value; the word "отсутствует" removes the field from the body. */
    static void override(Map<String, String> fields, String field, String rawValue) {
        if (ABSENT.equals(rawValue)) {
            fields.remove(field);
            return;
        }
        fields.put(field, rawValue);
    }

    static String json(Map<String, String> fields) {
        StringBuilder out = new StringBuilder("{");
        fields.forEach((name, raw) -> out.append(out.length() > 1 ? "," : "").append(quoted(name)).append(':').append(raw));
        return out.append('}').toString();
    }

    static String quoted(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
