package com.paylink.billers.electroco;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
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

class ElectroCoAdapterTest {

    private HttpServer server;
    private volatile String lastRequestBody;
    private volatile String lastPath;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respondWith(String json) {
        server.createContext("/", exchange -> {
            lastPath = exchange.getRequestURI().getPath();
            lastRequestBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    private ElectroCoAdapter adapter() {
        return new ElectroCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(2));
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0001"),
                new BillerId("ELECTROCO"),
                new ServiceId("ELECTRICITY"),
                "M-1",
                Money.of("180.50"));
    }

    @Test
    void paidMeansConfirmed() {
        respondWith("{\"status\":\"PAID\"}");

        assertThat(adapter().pay(payment())).isEqualTo(BillerOutcome.CONFIRMED);
    }

    @Test
    void rejectedMeansRefused() {
        respondWith("{\"status\":\"REJECTED\"}");

        assertThat(adapter().pay(payment())).isEqualTo(BillerOutcome.REFUSED);
    }

    @Test
    void sendsReferenceMeterAndAmountInPoundsToTheV1Endpoint() {
        respondWith("{\"status\":\"PAID\"}");

        adapter().pay(payment());

        assertThat(lastPath).isEqualTo("/v1/payments");
        assertThat(lastRequestBody)
                .contains("\"reference\":\"PAY-0001\"")
                .contains("\"meterNumber\":\"M-1\"")
                .contains("\"amount\":\"180.50\"");
    }
}
