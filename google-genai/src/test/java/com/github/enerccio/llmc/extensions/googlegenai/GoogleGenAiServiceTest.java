package com.github.enerccio.llmc.extensions.googlegenai;

import com.github.enerccio.llm.commons.domain.collections.ReasoningEffort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.enerccio.llm.commons.domain.model.impl.ExtensionAI;
import com.github.enerccio.llm.commons.domain.service.AILimitService;
import com.github.enerccio.llm.commons.domain.service.CancellationToken;
import com.github.enerccio.llm.commons.domain.service.RequestActivity;
import com.github.enerccio.llm.commons.domain.service.InferenceException;
import com.github.enerccio.llm.commons.domain.service.InferenceException.Type;
import com.github.enerccio.llm.commons.domain.service.InferenceService.*;
import com.github.enerccio.llm.commons.domain.service.TokenizerService;
import com.github.enerccio.llm.commons.domain.service.UsageService;
import com.github.enerccio.llm.commons.domain.service.function.FunctionDefinition;
import com.github.enerccio.llm.commons.domain.service.function.FunctionSet;
import com.github.enerccio.llm.commons.domain.service.inference.LLMChatMessage;
import com.github.enerccio.llm.commons.domain.service.inference.LLMRole;
import com.github.enerccio.llm.commons.domain.service.inference.LLMToolCall;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.github.enerccio.llmc.extensions.googlegenai.FakeGoogleServer.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The service against the Google Gen AI SDK and a fake server: what goes out on the wire and what comes back as chunks, rounds
 * and failures.
 */
class GoogleGenAiServiceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int WAIT_SECONDS = 20;

    private FakeGoogleServer server;
    private ExtensionAI ai;
    private GoogleGenAiInferenceService service;

    @BeforeEach
    void setUp() throws Exception {
        server = new FakeGoogleServer();
        ai = new ExtensionAI();
        ai.setExtensionId(GoogleGenAiFactory.EXTENSION_ID);
        ai.getSettings().addProperty("apiKey", "test-key");
        ai.getSettings().addProperty("model", "gemini-2.5-flash");
        ai.getSettings().addProperty("baseUrl", server.url());
        ai.getSettings().addProperty("maxRetries", 0);
        ai.setMaxCompletionTokens(2000);
        service = newService(ai);
    }

    @AfterEach
    void tearDown() {
        service.close();
        server.close();
    }

    private GoogleGenAiInferenceService newService(ExtensionAI ai) {
        GoogleGenAiInferenceService created = new GoogleGenAiInferenceService(ai, GoogleGenAiSettings.of(ai, key -> key),
                LoggerFactory.getLogger("test"));
        TokenizerService tokenizer = (TokenizerService) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{TokenizerService.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "countTokensApprox" -> (long) ((String) args[0]).length() / 4;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        UsageService usages = (UsageService) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{UsageService.class}, (proxy, method, args) -> null);
        AILimitService limits = (AILimitService) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{AILimitService.class}, (proxy, method, args) -> null);
        created.wire(tokenizer, null, usages, limits);
        return created;
    }

    private static List<LLMChatMessage> story() {
        return List.of(LLMChatMessage.of(LLMRole.SYSTEM, "You write fiction."), LLMChatMessage.of(LLMRole.USER, "Begin."));
    }

    private static FunctionSet lookup() {
        FunctionDefinition definition = FunctionDefinition.dynamic("lookup", "Looks a name up",
                (com.fasterxml.jackson.databind.node.ObjectNode) MAPPER.createObjectNode().put("type", "object")
                        .set("properties", MAPPER.createObjectNode().set("name", MAPPER.createObjectNode().put("type", "string"))),
                (continuation, arguments) -> continuation.complete("Mira is a ship's cook."));
        return FunctionSet.bind(List.of(definition), null);
    }

    /** Collects what a stream hands out. */
    private static final class Collector implements InferenceAsyncCallback {
        final List<String> response = Collections.synchronizedList(new ArrayList<>());
        final List<String> reasoning = Collections.synchronizedList(new ArrayList<>());
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final CountDownLatch done = new CountDownLatch(1);
        volatile boolean cancelled;
        volatile boolean completed;

        @Override
        public void onChunk(InferenceAsyncController controller, ChunkType type, String text) {
            (type == ChunkType.REASONING ? reasoning : response).add(text);
            controller.continueInference();
        }

        @Override
        public void onCompletion() {
            completed = true;
            done.countDown();
        }

        @Override
        public void onCancel() {
            cancelled = true;
            done.countDown();
        }

        @Override
        public void onError(Throwable exception) {
            error.set(exception);
            done.countDown();
        }

        @Override
        public boolean isDead() {
            return false;
        }

        @Override
        public void onFunctionCall(LLMToolCall call, String result, boolean failed) {
        }

        void await() throws InterruptedException {
            assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the request did not end");
        }

        String text() {
            return String.join("", response);
        }
    }

    /** What a round hands back, or how it ended. */
    private static final class RoundCollector implements InferenceRoundCallback {
        final AtomicReference<String> text = new AtomicReference<>();
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final CountDownLatch done = new CountDownLatch(1);
        volatile boolean cancelled;

        @Override
        public void onRound(String t, List<LLMToolCall> c, RoundUsage u) {
            text.set(t);
            done.countDown();
        }

        @Override
        public void onCancel() {
            cancelled = true;
            done.countDown();
        }

        @Override
        public void onError(Throwable exception) {
            error.set(exception);
            done.countDown();
        }

        void await() throws InterruptedException {
            assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the round did not end");
        }
    }

    // ---- the stream

    @Test
    void textArrivesAsChunksAndTheRequestCarriesTheInstructionAndTheMessages() throws Exception {
        server.stream(text("Hello, ", null), text("world.", "STOP"));
        Collector collector = new Collector();

        service.stream(story(), null, collector);
        collector.await();

        assertNull(collector.error.get());
        assertTrue(collector.completed);
        assertEquals("Hello, world.", collector.text());
        assertTrue(server.paths.get(0).endsWith("/models/gemini-2.5-flash:streamGenerateContent"), server.paths.get(0));
        JsonNode request = server.requests.get(0);
        assertEquals("You write fiction.", request.path("systemInstruction").path("parts").get(0).path("text").asText());
        assertEquals("Begin.", request.path("contents").get(0).path("parts").get(0).path("text").asText());
    }

    @Test
    void theReasoningBudgetIsSentInsteadOfTheEffort() throws Exception {
        server.stream(text("ok", "STOP"));
        ai.setMaxCompletionTokens(8000);
        ai.setEnabledReasoning(true);
        ai.setReasoningEffort(ReasoningEffort.LOW);
        ai.setReasoningBudgetEnabled(true);
        ai.setReasoningTokenBudget(3000);
        Collector collector = new Collector();

        service.stream(story(), null, collector);
        collector.await();

        JsonNode thinking = server.requests.get(0).path("generationConfig").path("thinkingConfig");
        assertEquals(3000, thinking.path("thinkingBudget").asInt());
        assertTrue(thinking.path("includeThoughts").asBoolean());
        assertFalse(thinking.has("thinkingLevel"));
    }

    @Test
    void streamThatEndsWithoutAReasonIsAConnectionError() throws Exception {
        server.stream(text("half of", null));
        Collector collector = new Collector();

        service.stream(story(), null, collector);
        collector.await();

        assertEquals("half of", collector.text());
        assertFalse(collector.completed);
        assertEquals(Type.CONNECTION, assertInstanceOf(InferenceException.class, collector.error.get()).getType());
    }

    @Test
    void thinkingThatUsedUpTheResponseBeforeAnyTextIsAnErrorWithTheReason() throws Exception {
        server.stream(thought("Let me think about it at length.", null), finish("MAX_TOKENS"));
        Collector collector = new Collector();

        service.stream(story(), null, collector);
        collector.await();

        assertEquals(List.of("Let me think about it at length."), collector.reasoning);
        assertFalse(collector.completed, "what the model thought is not an answer");
        InferenceException error = assertInstanceOf(InferenceException.class, collector.error.get());
        assertEquals(Type.BAD_REQUEST, error.getType());
        assertTrue(error.getProviderMessage().contains("MAX_TOKENS"));
    }

    // ---- one round

    @Test
    void roundThatForbidsCallsKeepsTheDeclarationsAndSetsTheModeNone() throws Exception {
        server.reply(text("In words.", "STOP"));
        RoundCollector collector = new RoundCollector();

        service.round(story(), null, lookup(), true, collector);
        collector.await();

        assertNull(collector.error.get());
        assertEquals("In words.", collector.text.get());
        JsonNode request = server.requests.get(0);
        assertEquals("lookup", request.path("tools").get(0).path("functionDeclarations").get(0).path("name").asText());
        assertEquals("NONE", request.path("toolConfig").path("functionCallingConfig").path("mode").asText());
    }

    @Test
    void aRequestThatIsStoppedJustBeforeItsHttpCallSendsNothing() throws Exception {
        server.reply(text("too late", "STOP"));
        AtomicReference<CancellationToken> token = new AtomicReference<>();
        CountDownLatch started = new CountDownLatch(1);
        // told between the last look at the token and the HTTP call: the user stops the request right there
        RequestActivity stopping = contextId -> {
            try {
                assertTrue(started.await(WAIT_SECONDS, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            token.get().cancel();
            return RequestActivity.NONE;
        };
        java.lang.reflect.Field tracker = GoogleGenAiInferenceService.class.getDeclaredField("activityTracker");
        tracker.setAccessible(true);
        tracker.set(service, stopping);
        RoundCollector collector = new RoundCollector();

        token.set(service.round(story(), null, null, collector));
        started.countDown();
        collector.await();

        assertTrue(collector.cancelled);
        assertNull(collector.error.get());
        assertTrue(server.requests.isEmpty(), "the call was cancelled before it was sent");
    }

    @Test
    void roundThatAllowsCallsSetsNoMode() throws Exception {
        server.reply(text("ok", "STOP"));
        RoundCollector collector = new RoundCollector();

        service.round(story(), null, lookup(), false, collector);
        collector.await();

        JsonNode request = server.requests.get(0);
        assertEquals("lookup", request.path("tools").get(0).path("functionDeclarations").get(0).path("name").asText());
        assertFalse(request.has("toolConfig"));
    }
}
