package com.paylink.billers.electroco;

import com.paylink.billers.BillerPayment;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Builds and reads the JSON that ElectroCo v1 speaks. This is the only class
 * that knows the wire format, so a new ElectroCo version changes this package only.
 */
final class ElectroCoJson {

    private static final JsonMapper MAPPER = new JsonMapper();

    private ElectroCoJson() {
    }

    static String paymentRequest(BillerPayment payment) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("reference", payment.reference().value());
        node.put("meterNumber", payment.billerAccountRef());
        node.put("amount", payment.amount().amount().toPlainString());
        return MAPPER.writeValueAsString(node);
    }

    static Optional<String> status(String json) {
        return MAPPER.readTree(json).path("status").asStringOpt()
                .filter(value -> !value.isBlank());
    }
}