package com.paylink.billers.electroco;

import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillerPayment;
import java.util.Optional;
import tools.jackson.core.JacksonException;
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

    static String inquiryRequest(BillInquiry inquiry) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("meterNumber", inquiry.billerAccountRef());
        return MAPPER.writeValueAsString(node);
    }

    /**
     * The status field of an answer, or empty when the answer is not valid JSON
     * or has no status.
     */
    static Optional<ElectroCoStatus> status(String json) {
        return text(json, "status").flatMap(ElectroCoStatus::parse);
    }

    /**
     * The amount field of an answer, or empty when it is missing.
     */
    static Optional<String> amount(String json) {
        return text(json, "amount");
    }

    private static Optional<String> text(String json, String field) {
        try {
            return MAPPER.readTree(json).path(field).asStringOpt()
                    .filter(value -> !value.isBlank());
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }
}