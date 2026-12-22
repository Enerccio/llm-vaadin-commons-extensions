package com.github.enerccio.llmc.extensions.googlegenai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CountDownLatch;

/**
 * A stand-in for the Gemini API: answers the requests with what the test queued, in order, and keeps what it was sent. The real
 * SDK talks to it, so the streaming format and the request bodies are the ones of the wire.
 */
final class FakeGoogleServer implements AutoCloseable {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private record Reply(int status, String contentType, String body) {}

    private final HttpServer server;
    private final Deque<Reply> replies = new ArrayDeque<>();
    final List<String> paths = Collections.synchronizedList(new ArrayList<>());
    final List<JsonNode> requests = Collections.synchronizedList(new ArrayList<>());
    // counted down by each request that arrives
    final CountDownLatch arrived = new CountDownLatch(1);

    FakeGoogleServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                byte[] body = exchange.getRequestBody().readAllBytes();
                paths.add(exchange.getRequestURI().getPath());
                requests.add(body.length == 0 ? MAPPER.nullNode() : MAPPER.readTree(body));
                arrived.countDown();
                Reply reply;
                synchronized (replies) {
                    reply = replies.poll();
                }
                if (reply == null) {
                    reply = new Reply(500, "application/json", "{\"error\":{\"code\":500,\"message\":\"nothing was queued\",\"status\":\"INTERNAL\"}}");
                }
                exchange.getResponseHeaders().add("Content-Type", reply.contentType());
                byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(reply.status(), bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } catch (IOException ignored) {
                // the client went away
            }
        });
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** The whole answer of a request that is not streamed. */
    FakeGoogleServer reply(String response) {
        synchronized (replies) {
            replies.add(new Reply(200, "application/json", response));
        }
        return this;
    }

    /** A streamed answer made of the responses, one event each. */
    FakeGoogleServer stream(String... responses) {
        StringBuilder events = new StringBuilder();
        for (String response : responses) {
            events.append("data: ").append(response).append("\n\n");
        }
        synchronized (replies) {
            replies.add(new Reply(200, "text/event-stream", events.toString()));
        }
        return this;
    }

    // ---- responses

    /** A response whose candidate wrote the text; with the reason the answer ended, or null when it goes on. */
    static String text(String text, String finishReason) {
        return candidate("{\"text\":" + MAPPER.valueToTree(text) + "}", finishReason);
    }

    /** A response whose candidate thought the text. */
    static String thought(String text, String finishReason) {
        return candidate("{\"text\":" + MAPPER.valueToTree(text) + ",\"thought\":true}", finishReason);
    }

    /** A response with no parts that only says why the answer ended. */
    static String finish(String finishReason) {
        return candidate(null, finishReason);
    }

    private static String candidate(String part, String finishReason) {
        return "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[" + (part == null ? "" : part) + "]}"
                + (finishReason == null ? "" : ",\"finishReason\":\"" + finishReason + "\"") + "}],"
                + "\"usageMetadata\":{\"promptTokenCount\":10,\"candidatesTokenCount\":3}}";
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
