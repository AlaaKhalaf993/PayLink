package com.paylink.billers.electroco;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillNotFoundException;
import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.billers.BillerUnavailableException;
import com.paylink.shared.Money;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Adapter for ElectroCo v1 (electricity bills): REST and JSON, amounts in pounds.
 * For a payment, only PAID and REJECTED are trusted answers; anything else
 * (timeout, network error, HTTP error, unreadable JSON, unknown status) is
 * UNKNOWN, because ElectroCo may have received it. For an inquiry nothing has
 * moved, so such an answer is BillerUnavailableException.
 */
public class ElectroCoAdapter implements BillerAdapter {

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
        String account = inquiry.billerAccountRef();
        try {
            HttpResponse<String> response =
                    postJson("/v1/inquiry", ElectroCoJson.inquiryRequest(inquiry));
            if (response.statusCode() != HTTP_OK) {
                throw new BillerUnavailableException(
                        "ElectroCo answered HTTP " + response.statusCode());
            }
            ElectroCoStatus status = ElectroCoJson.status(response.body())
                    .orElseThrow(() -> new BillerUnavailableException(
                            "ElectroCo answer has no known status"));
            if (status == ElectroCoStatus.NOT_FOUND) {
                throw new BillNotFoundException(account);
            }
            if (status != ElectroCoStatus.OK) {
                throw new BillerUnavailableException("ElectroCo answered status " + status);
            }
            String amount = ElectroCoJson.amount(response.body())
                    .orElseThrow(() -> new BillerUnavailableException(
                            "ElectroCo answer has no amount"));
            return new BillInfo(account, parseMoney(amount));
        } catch (IOException e) {
            throw new BillerUnavailableException("ElectroCo did not answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BillerUnavailableException("ElectroCo call interrupted", e);
        }
    }

    @Override
    public BillerOutcome pay(BillerPayment payment) {
        try {
            HttpResponse<String> response =
                    postJson("/v1/payments", ElectroCoJson.paymentRequest(payment));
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

    private HttpResponse<String> postJson(String path, String body)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static BillerOutcome outcomeOf(ElectroCoStatus status) {
        return switch (status) {
            case PAID -> BillerOutcome.CONFIRMED;
            case REJECTED -> BillerOutcome.REFUSED;
            default -> BillerOutcome.UNKNOWN;
        };
    }

    private static Money parseMoney(String amount) {
        try {
            return Money.of(amount);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new BillerUnavailableException("ElectroCo sent an invalid amount", e);
        }
    }
}