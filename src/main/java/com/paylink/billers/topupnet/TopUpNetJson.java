package com.paylink.billers.topupnet;

import com.paylink.billers.BillerPayment;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Builds and reads the JSON that TopUpNet speaks. This is the only class
 * that knows the wire format.
 */
final class TopUpNetJson {

    private static final JsonMapper MAPPER = new JsonMapper();

    private TopUpNetJson() {
    }

    static String topUpRequest(BillerPayment payment) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("reference", payment.reference().value());
        node.put("phone", payment.billerAccountRef());
        node.put("amount", payment.amount().amount().toPlainString());
        return MAPPER.writeValueAsString(node);
    }

    /**
     * The status field of an answer, or empty when the answer is not valid
     * JSON or has no status.
     */
    static Optional<TopUpNetStatus> status(String json) {
        try {
            return MAPPER.readTree(json).path("status").asStringOpt()
                    .flatMap(TopUpNetStatus::parse);
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }
}