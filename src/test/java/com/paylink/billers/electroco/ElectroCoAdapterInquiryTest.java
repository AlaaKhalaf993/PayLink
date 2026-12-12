package com.paylink.billers.electroco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillNotFoundException;
import com.paylink.billers.BillerUnavailableException;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ElectroCoAdapterInquiryTest {

    private HttpServer server;
    private volatile String lastPath;
    private volatile String lastRequestBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private ElectroCoAdapter adapterWith(HttpHandler handler) {
        server.createContext("/", handler);
        server.start();
        return new ElectroCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofMillis(300));
    }

    private HttpHandler json(String body) {
        return exchange -> {
            lastPath = exchange.getRequestURI().getPath();
            lastRequestBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        };
    }

    private static BillInquiry inquiry() {
        return new BillInquiry(
                new BillerId("ELECTROCO"), new ServiceId("ELECTRICITY"), "M-1");
    }

    @Test
    void returnsTheAmountDueWhenTheMeterExists() {
        ElectroCoAdapter adapter =
                adapterWith(json("{\"status\":\"OK\",\"amount\":\"180.50\"}"));

        BillInfo info = adapter.inquire(inquiry());

        assertThat(info).isEqualTo(new BillInfo("M-1", Money.of("180.50")));
    }

    @Test
    void sendsTheMeterNumberToTheV1InquiryEndpoint() {
        ElectroCoAdapter adapter =
                adapterWith(json("{\"status\":\"OK\",\"amount\":\"180.50\"}"));

        adapter.inquire(inquiry());

        assertThat(lastPath).isEqualTo("/v1/inquiry");
        assertThat(lastRequestBody).contains("\"meterNumber\":\"M-1\"");
    }

    @Test
    void unknownMeterThrowsBillNotFound() {
        ElectroCoAdapter adapter = adapterWith(json("{\"status\":\"NOT_FOUND\"}"));

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillNotFoundException.class);
    }

    @Test
    void slowerThanTheTimeoutThrowsBillerUnavailable() {
        ElectroCoAdapter adapter = adapterWith(exchange -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }

    @Test
    void anAnswerWithoutAUsableAmountThrowsBillerUnavailable() {
        ElectroCoAdapter missing = adapterWith(json("{\"status\":\"OK\"}"));

        assertThatThrownBy(() -> missing.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }
}
