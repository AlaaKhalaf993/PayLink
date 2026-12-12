package com.paylink.billers.electroco;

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
 * Adapter for ElectroCo v1 (electricity bills): REST and JSON, amounts in pounds.
 */
public class ElectroCoAdapter implements BillerAdapter {

    private static final String PAID = "PAID";

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http = HttpClient.newHttpClient();

    public ElectroCoAdapter(String baseUrl, Duration timeout) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
    }

    @Override
    public BillInfo inquire(BillInquiry inquiry) {
        throw new UnsupportedOperationException("ElectroCo inquiry is not implemented yet");
    }

    @Override
    public BillerOutcome pay(BillerPayment payment) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/payments"))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(ElectroCoJson.paymentRequest(payment)))
                .build();
        try {
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString());
            String status = ElectroCoJson.status(response.body())
                    .orElseThrow(() -> new IllegalStateException("ElectroCo answer has no status"));
            return PAID.equals(status) ? BillerOutcome.CONFIRMED : BillerOutcome.REFUSED;
        } catch (IOException e) {
            throw new IllegalStateException("ElectroCo call failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("ElectroCo call interrupted", e);
        }
    }
}