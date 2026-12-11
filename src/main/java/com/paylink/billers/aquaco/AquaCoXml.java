package com.paylink.billers.aquaco;

import com.paylink.billers.BillerPayment;
import java.util.Optional;

/**
 * Builds and reads the XML that AquaCo speaks. Customer input is always
 * escaped before it goes into the request.
 */
final class AquaCoXml {

    private static final String RESULT_OPEN = "<ResultCode>";
    private static final String RESULT_CLOSE = "</ResultCode>";

    private AquaCoXml() {
    }

    static String payRequest(BillerPayment payment) {
        return "<PayRequest>"
                + element("Reference", payment.reference().value())
                + element("AccountNumber", payment.billerAccountRef())
                + element("Amount", payment.amount().amount().toPlainString())
                + "</PayRequest>";
    }

    static Optional<String> resultCode(String xml) {
        int start = xml.indexOf(RESULT_OPEN);
        int end = xml.indexOf(RESULT_CLOSE);
        if (start < 0 || end < start) {
            return Optional.empty();
        }
        return Optional.of(xml.substring(start + RESULT_OPEN.length(), end).trim());
    }

    private static String element(String name, String value) {
        return "<" + name + ">" + escape(value) + "</" + name + ">";
    }

    private static String escape(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
