package com.example.billing.acceptance;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Steps that quote and apply plan changes of a subscription, including raw request bodies.
 */
public class PlanChangeSteps {

    private static final String APPLY = "plan-change";
    private static final String QUOTE = "plan-change/quote";

    private final ScenarioWorld world;
    private final Map<String, String> body = new LinkedHashMap<>();

    public PlanChangeSteps(ScenarioWorld world) {
        this.world = world;
    }

    @Когда("текущей подписке меняют тариф на {string} и {int} мест с моментом {string} по ключу {string}")
    public void apply(String plan, int seats, String moment, String key) {
        send(APPLY, world.subscriptionId(), key, request(plan, seats, CreditGrantSteps.quoted(moment), key));
    }

    @Когда("текущей подписке меняют тариф на {string} и {int} мест с моментом null по ключу {string}")
    public void applyWithNullMoment(String plan, int seats, String key) {
        send(APPLY, world.subscriptionId(), key, request(plan, seats, "null", key));
    }

    @Когда("текущей подписке меняют тариф на {string} и {int} мест без момента смены по ключу {string}")
    public void applyWithoutMoment(String plan, int seats, String key) {
        send(APPLY, world.subscriptionId(), key, request(plan, seats, null, key));
    }

    @Когда("текущей подписке меняют тариф на {string} и {int} мест с моментом {string} по ключу {string}, окружённому пробелами")
    public void applyWithPaddedKey(String plan, int seats, String moment, String key) {
        send(APPLY, world.subscriptionId(), key, request(plan, seats, CreditGrantSteps.quoted(moment), "  " + key + "  "));
    }

    @Когда("для текущей подписки запрашивают расчёт смены на тариф {string} и {int} мест с моментом {string}")
    public void quote(String plan, int seats, String moment) {
        send(QUOTE, world.subscriptionId(), "", request(plan, seats, CreditGrantSteps.quoted(moment), null));
    }

    @Когда("для текущей подписки запрашивают расчёт смены на тариф {string} и {int} мест без момента смены")
    public void quoteWithoutMoment(String plan, int seats) {
        send(QUOTE, world.subscriptionId(), "", request(plan, seats, null, null));
    }

    @Когда("для текущей подписки запрашивают расчёт смены на тариф {string} и на одно место меньше, чем {int}, с моментом {string}")
    public void quoteBelow(String plan, int seats, String moment) {
        quote(plan, seats - 1, moment);
    }

    @Когда("для текущей подписки запрашивают расчёт смены на тариф {string} и на одно место больше, чем {int}, с моментом {string}")
    public void quoteAbove(String plan, int seats, String moment) {
        quote(plan, seats + 1, moment);
    }

    @Когда("в {string} текущей подписки отправляют тариф {string}, {int} мест, момент {string} и ключ {string}")
    public void sendToCurrent(String address, String plan, int seats, String moment, String key) {
        send(address, world.subscriptionId(), key, request(plan, seats, CreditGrantSteps.quoted(moment), key));
    }

    @Когда("в {string} подписки {string} отправляют тариф {string}, {int} мест, момент {string} и ключ {string}")
    public void sendToSubscription(String address, String subscription, String plan, int seats, String moment, String key) {
        send(address, subscription, key, request(plan, seats, CreditGrantSteps.quoted(moment), key));
    }

    @Дано("тело смены тарифа: ключ {string}, тариф {string}, {int} мест, момент {string}")
    public void changeBody(String key, String plan, int seats, String moment) {
        body.clear();
        body.put("idempotencyKey", CreditGrantSteps.quoted(key));
        body.put("targetPlanCode", CreditGrantSteps.quoted(plan));
        body.put("targetSeats", String.valueOf(seats));
        body.put("effectiveAt", CreditGrantSteps.quoted(moment));
    }

    @Когда("^тело смены отправляют в \"([^\"]*)\" текущей подписки, где поле \"([^\"]*)\" — (.*), а поле \"([^\"]*)\" — (.*)$")
    public void sendBodyWithTwoFields(String address, String field, String value, String otherField, String otherValue) {
        Map<String, String> fields = new LinkedHashMap<>(body);
        CreditGrantSteps.override(fields, field, value);
        CreditGrantSteps.override(fields, otherField, otherValue);
        send(address, world.subscriptionId(), "", CreditGrantSteps.json(fields));
    }

    @Когда("^тело смены отправляют в \"([^\"]*)\" текущей подписки, где поле \"([^\"]*)\" — ((?:(?!, а поле).)*)$")
    public void sendBodyWithField(String address, String field, String value) {
        Map<String, String> fields = new LinkedHashMap<>(body);
        CreditGrantSteps.override(fields, field, value);
        send(address, world.subscriptionId(), "", CreditGrantSteps.json(fields));
    }

    @Когда("запрашивают историю смен текущей подписки")
    public void requestHistory() {
        world.get("/api/subscriptions/" + world.subscriptionId() + "/plan-changes");
    }

    @Когда("запрашивают историю смен подписки {string}")
    public void requestHistoryOf(String subscription) {
        world.get("/api/subscriptions/" + subscription + "/plan-changes");
    }

    private void send(String address, String subscription, String key, String json) {
        JsonNode response = world.post("/api/subscriptions/" + subscription + "/" + address, json);
        world.changeSent(key.trim(), response, world.status());
    }

    /** JSON body of a plan change; a null moment leaves effectiveAt out, a null key leaves idempotencyKey out. */
    private static String request(String plan, int seats, String rawMoment, String key) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (key != null) {
            fields.put("idempotencyKey", CreditGrantSteps.quoted(key));
        }
        fields.put("targetPlanCode", CreditGrantSteps.quoted(plan));
        fields.put("targetSeats", String.valueOf(seats));
        if (rawMoment != null) {
            fields.put("effectiveAt", rawMoment);
        }
        return CreditGrantSteps.json(fields);
    }
}
