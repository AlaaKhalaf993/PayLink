package com.paylink.billers.topupnet;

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
 * Adapter for TopUpNet (mobile top-up): REST and JSON, asynchronous.
 * ACCEPTED means the result will come later by callback, so it is PENDING.
 */
public class TopUpNetAdapter implements BillerAdapter {

    private static final String ACCEPTED = "ACCEPTED";

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http = HttpClient.newHttpClient();

    public TopUpNetAdapter(String baseUrl, Duration timeout) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
    }

    @Override
    public BillInfo inquire(BillInquiry inquiry) {
        throw new UnsupportedOperationException("TopUpNet has no bill inquiry");
    }

    @Override
    public BillerOutcome pay(BillerPayment payment) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/topup"))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(TopUpNetJson.topUpRequest(payment)))
                .build();
        try {
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString());
            String status = TopUpNetJson.status(response.body())
                    .orElseThrow(() -> new IllegalStateException("TopUpNet answer has no status"));
            return ACCEPTED.equals(status) ? BillerOutcome.PENDING : BillerOutcome.REFUSED;
        } catch (IOException e) {
            throw new IllegalStateException("TopUpNet call failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("TopUpNet call interrupted", e);
        }
    }
}