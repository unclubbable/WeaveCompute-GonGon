package com.zhishuan.model.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillClientTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private HttpServer server;
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> token = new AtomicReference<>();
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();
    private final List<Integer> batchSizes = new CopyOnWriteArrayList<>();
    private volatile boolean withCostFields;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/bill/internal/usage/key-summary", this::handle);
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void postsInternalTokenAndKeyIdsAndDropsCostFields() throws Exception {
        withCostFields = true;
        BillClient client = new BillClient("http://127.0.0.1:" + server.getAddress().getPort() + "/", "test-token");

        Map<Long, Map<String, Object>> out = client.keyUsageSummaries(Arrays.asList(3L, 2L, 3L, null));

        assertEquals("POST", method.get());
        assertEquals("/api/bill/internal/usage/key-summary", path.get());
        assertEquals("test-token", token.get());
        Map<?, ?> body = mapper.readValue(requestBody.get(), Map.class);
        assertEquals(Arrays.asList(3, 2), body.get("apiKeyIds"));
        assertEquals(1, calls.get());

        // bill 只返回有调用的 id；从未使用的 2 不在 map 中，由 service 补零
        assertEquals(new HashSet<>(Arrays.asList(3L)), out.keySet());
        Map<String, Object> usage = out.get(3L);
        assertEquals(new HashSet<>(Arrays.asList(
                "calls", "promptTokens", "completionTokens", "totalTokens", "userAmount", "lastUsedAt")),
                usage.keySet());
        assertEquals(2L, usage.get("calls"));
        assertEquals(10L, usage.get("promptTokens"));
        assertEquals(20L, usage.get("completionTokens"));
        assertEquals(30L, usage.get("totalTokens"));
        assertEquals(5L, usage.get("userAmount"));
        assertEquals("2026-12-25 15:37:15", usage.get("lastUsedAt"));
        assertTrue(!usage.containsKey("upstreamAmount") && !usage.containsKey("feeAmount"));
        assertEquals(6, usage.size());
    }

    @Test
    void omitsLastUsedAtForMissingValueAndZeroFillsLocally() {
        BillClient client = new BillClient("http://127.0.0.1:" + server.getAddress().getPort(), "t");
        Map<String, Object> zero = BillClient.zeroKeyUsage();
        assertEquals(new HashSet<>(Arrays.asList(
                "calls", "promptTokens", "completionTokens", "totalTokens", "userAmount", "lastUsedAt")),
                zero.keySet());
        assertEquals(0L, zero.get("calls"));
        assertNull(zero.get("lastUsedAt"));
        assertEquals(0, client.keyUsageSummaries(new ArrayList<>()).size());
        assertEquals(0, calls.get());
    }

    @Test
    void chunksMoreThanOneThousandIds() throws Exception {
        BillClient client = new BillClient("http://127.0.0.1:" + server.getAddress().getPort(), "t");
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= 1001; i++) {
            ids.add(i);
        }
        client.keyUsageSummaries(ids);
        assertEquals(2, calls.get());
        assertEquals(Arrays.asList(1000, 1), batchSizes);
    }

    private void handle(HttpExchange exchange) throws IOException {
        calls.incrementAndGet();
        method.set(exchange.getRequestMethod());
        path.set(exchange.getRequestURI().getPath());
        token.set(exchange.getRequestHeaders().getFirst("X-Zhishuan-Internal-Token"));
        requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        Map<?, ?> body = mapper.readValue(requestBody.get(), Map.class);
        batchSizes.add(((List<?>) body.get("apiKeyIds")).size());
        String extra = withCostFields
                ? ",\"upstreamAmount\":999,\"feeAmount\":99,\"channelId\":7,\"contractId\":8"
                : "";
        String json = "{\"code\":0,\"msg\":\"成功\",\"data\":{\"summaries\":["
                + "{\"apiKeyId\":3,\"calls\":2,\"promptTokens\":10,\"completionTokens\":20,"
                + "\"totalTokens\":30,\"userAmount\":5,\"lastUsedAt\":\"2026-12-25 15:37:15\"" + extra + "}"
                + "]}}";
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
