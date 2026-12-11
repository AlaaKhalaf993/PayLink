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

/**
 * Adapter for AquaCo (water bills): SOAP-style XML over HTTP.
 */
public class AquaCoAdapter implements BillerAdapter {

    private static final String SUCCESS_CODE = "00";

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
                + "<Reference>" + payment.reference().value() + "</Reference>"
                + "<AccountNumber>" + payment.billerAccountRef() + "</AccountNumber>"
                + "<Amount>" + payment.amount().amount().toPlainString() + "</Amount>"
                + "</PayRequest>";
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/pay"))
                .timeout(timeout)
                .header("Content-Type", "text/xml")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString());
            String code = resultCode(response.body());
            return SUCCESS_CODE.equals(code) ? BillerOutcome.CONFIRMED : BillerOutcome.REFUSED;
        } catch (IOException e) {
            throw new IllegalStateException("AquaCo call failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("AquaCo call interrupted", e);
        }
    }

    private static String resultCode(String xml) {
        String open = "<ResultCode>";
        int start = xml.indexOf(open);
        int end = xml.indexOf("</ResultCode>");
        if (start < 0 || end < 0) {
            throw new IllegalStateException("AquaCo response has no ResultCode");
        }
        return xml.substring(start + open.length(), end).trim();
    }
}
