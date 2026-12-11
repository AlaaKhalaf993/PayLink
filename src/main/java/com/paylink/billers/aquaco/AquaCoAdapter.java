package com.paylink.billers.aquaco;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Adapter for AquaCo (water bills): SOAP-style XML over HTTP.
 * If AquaCo's answer cannot be trusted (timeout, network error, HTTP error,
 * unreadable XML) the payment is UNKNOWN, because AquaCo may have received it.
 */
public class AquaCoAdapter implements BillerAdapter {

    private static final String SUCCESS_CODE = "00";
    private static final int HTTP_OK = 200;

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http = HttpClient.newHttpClient();

    public AquaCoAdapter(String baseUrl, Duration timeout) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
    }

    @Override
    public BillInfo inquire(BillInquiry inquiry) {
        throw new UnsupportedOperationException("AquaCo inquiry is not implemented yet");
    }

    @Override
    public BillerOutcome pay(BillerPayment payment) {
        String body = "<PayRequest>"
                + "<Reference>" + escape(payment.reference().value()) + "</Reference>"
                + "<AccountNumber>" + escape(payment.billerAccountRef()) + "</AccountNumber>"
                + "<Amount>" + escape(payment.amount().amount().toPlainString()) + "</Amount>"
                + "</PayRequest>";
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/pay"))
                .timeout(timeout)
                .header("Content-Type", "text/xml")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != HTTP_OK) {
                return BillerOutcome.UNKNOWN;
            }
            return resultCode(response.body())
                    .map(code -> SUCCESS_CODE.equals(code)
                            ? BillerOutcome.CONFIRMED
                            : BillerOutcome.REFUSED)
                    .orElse(BillerOutcome.UNKNOWN);
        } catch (IOException e) {
            return BillerOutcome.UNKNOWN;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return BillerOutcome.UNKNOWN;
        }
    }

    private static String escape(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static Optional<String> resultCode(String xml) {
        String open = "<ResultCode>";
        int start = xml.indexOf(open);
        int end = xml.indexOf("</ResultCode>");
        if (start < 0 || end < start) {
            return Optional.empty();
        }
        return Optional.of(xml.substring(start + open.length(), end).trim());
    }
}