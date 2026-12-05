package data_access;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class OanorHandOddsGatewayTest {
    private HttpServer server;
    private String endpoint;
    private OanorHandOddsGateway odds;
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> query = new AtomicReference<>();
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> key = new AtomicReference<>();

    @BeforeEach
    void startLocalServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/odds";
        odds = new OanorHandOddsGateway(endpoint, "test-fixture");
    }

    @AfterEach
    void stopLocalServer() {
        server.stop(0);
    }

    private void replyWith(int status, String body) {
        server.createContext("/v1/odds", exchange -> {
            calls.incrementAndGet();
            query.set(exchange.getRequestURI().getRawQuery());
            method.set(exchange.getRequestMethod());
            key.set(exchange.getRequestHeaders().getFirst("x-oanor-key"));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
    }

    @ParameterizedTest
    @CsvSource({"'',1", "'',5", "QsJsTs,2", "QsJsTs2c,3", "QsJsTs2c4d,4"})
    void sendsTheBotsCardsBoardAndOpponentCount(String board, int opponents) throws Exception {
        replyWith(200, "{\"data\":{\"win_percent\":66.5,\"equity_percent\":67.22}}");
        assertEquals(0.665, odds.getWinProbability("AsKs", board, opponents), 1e-9);
        assertEquals("GET", method.get());
        assertEquals("test-fixture", key.get());

        Map<String, String> params = new HashMap<>();
        for (String pair : query.get().split("&")) {
            String[] fields = pair.split("=", 2);
            params.put(fields[0], fields[1]);
        }
        assertEquals("AsKs", params.get("hero"));
        assertEquals(String.valueOf(opponents), params.get("opponents"));
        if (board.isEmpty()) {
            assertFalse(params.containsKey("board"));
        } else {
            assertEquals(board, params.get("board"));
        }
        assertEquals(1, calls.get());
    }

    @Test
    void twoBotsAtOneTableSendTheirOwnHoleCards() throws Exception {
        replyWith(200, "{\"data\":{\"win_percent\":45}}");
        odds.getWinProbability("AsKs", "", 2);
        assertTrue(query.get().contains("hero=AsKs"));
        odds.getWinProbability("7h7d", "", 2);
        assertTrue(query.get().contains("hero=7h7d"));
        assertEquals(2, calls.get());
    }

    @Test
    void zeroAndHundredPercentAreValid() throws IOException {
        assertEquals(0.0, OanorHandOddsGateway.readProbability("{\"data\":{\"win_percent\":0}}"));
        assertEquals(1.0, OanorHandOddsGateway.readProbability("{\"data\":{\"win_percent\":100}}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid json", "{}", "{\"data\":{\"tie_percent\":2}}",
            "{\"data\":{\"win_percent\":-1}}", "{\"data\":{\"win_percent\":101}}",
            "{\"data\":{\"win_percent\":\"unknown\"}}"})
    void invalidResponseCannotBecomeARealProbability(String body) {
        assertThrows(IOException.class, () -> OanorHandOddsGateway.readProbability(body));
    }

    @ParameterizedTest
    @CsvSource({"As,'',2", "XsKs,'',2", "AsKs,QsJs,2", "AsKs,'',0", "AsKs,'',6"})
    void invalidHandBoardOrOpponentCountMakesNoRequest(String hand, String board, int opponents) {
        replyWith(200, "{\"data\":{\"win_percent\":50}}");
        assertThrows(IllegalArgumentException.class, () -> odds.getWinProbability(hand, board, opponents));
        assertEquals(0, calls.get());
    }

    @Test
    void missingKeyMakesNoRequest() {
        replyWith(200, "{\"data\":{\"win_percent\":50}}");
        OanorHandOddsGateway unconfigured = new OanorHandOddsGateway(endpoint, "");
        assertThrows(IOException.class, () -> unconfigured.getWinProbability("AsKs", "", 2));
        assertEquals(0, calls.get());
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 402, 429, 503})
    void errorResponseReportsItsStatus(int status) {
        replyWith(status, "{}");
        IOException error = assertThrows(IOException.class, () -> odds.getWinProbability("AsKs", "", 2));
        assertTrue(error.getMessage().contains(String.valueOf(status)));
        assertEquals(1, calls.get());
    }
}
