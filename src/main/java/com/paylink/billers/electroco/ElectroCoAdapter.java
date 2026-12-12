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
 * Only PAID and REJECTED are trusted answers. Anything else (timeout, network
 * error, HTTP error, unreadable JSON, unknown status) is UNKNOWN, because
 * ElectroCo may have received the payment.
 */
public class ElectroCoAdapter implements BillerAdapter {

    private static final String PAID = "PAID";
    private static final String REJECTED = "REJECTED";
    private static final int HTTP_OK = 200;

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
            if (response.statusCode() != HTTP_OK) {
                return BillerOutcome.UNKNOWN;
            }
            return ElectroCoJson.status(response.body())
                    .map(ElectroCoAdapter::outcomeOf)
                    .orElse(BillerOutcome.UNKNOWN);
        } catch (IOException e) {
            return BillerOutcome.UNKNOWN;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return BillerOutcome.UNKNOWN;
        }
    }

    private static BillerOutcome outcomeOf(String status) {
        if (PAID.equals(status)) {
            return BillerOutcome.CONFIRMED;
        }
        if (REJECTED.equals(status)) {
            return BillerOutcome.REFUSED;
        }
        return BillerOutcome.UNKNOWN;
    }
}