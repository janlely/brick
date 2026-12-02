package io.github.janlely.brick.core;

import io.github.janlely.brick.core.exception.FlowError;
import io.github.janlely.brick.core.exception.KnownErrorHandler;
import io.github.janlely.brick.core.exception.UnknownErrorHandler;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Tests for error handling: FlowError, KnownErrorHandler, UnknownErrorHandler,
 * and error handling integration with the Builder.
 */
public class ErrorHandlingTest {

    // ---- FlowError ----------------------------------------------------

    @Test
    public void flowErrorStoresTypeAndContent() {
        FlowError e = new FlowError(42, "something went wrong");
        assertEquals(42, e.getType());
        assertEquals("something went wrong", e.getContent());
    }

    @Test
    public void flowErrorWithInnerException() {
        NullPointerException inner = new NullPointerException("npe");
        FlowError e = new FlowError(1, "wrapped", inner);
        assertEquals(1, e.getType());
        assertEquals("wrapped", e.getContent());
        assertSame(inner, e.getCause());
    }

    @Test
    public void flowErrorExtendsRuntimeException() {
        FlowError e = new FlowError(1, "msg");
        assertTrue(e instanceof RuntimeException);
    }

    // ---- KnownErrorHandler --------------------------------------------

    @Test
    public void knownErrorHandlerReturnsFallbackValue() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .onError(1, (content, ctx) -> "recovered: " + content)
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, ctx) -> true,
                (i, ctx) -> new FlowError(1, "boom")))
            .build();
        assertEquals("recovered: boom", flow.run(42, null));
    }

    @Test
    public void knownErrorHandlerReceivesContext() {
        AtomicInteger ctx = new AtomicInteger(0);
        Flow<Integer, String, AtomicInteger> flow =
            new FlowMaker<Integer, String, AtomicInteger>("test")
                .flowBuilder()
                .onError(1, (content, c) -> {
                    c.incrementAndGet();
                    return "handled";
                })
                .throwWhen(new ThrowWhenFlow<>("throw",
                    (i, c) -> true,
                    (i, c) -> new FlowError(1, c.get())))
                .build();
        assertEquals("handled", flow.run(0, ctx));
        assertEquals(1, ctx.get());
    }

    @Test(expected = FlowError.class)
    public void unmatchedErrorTypePropagates() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .onError(1, (content, ctx) -> "recovered") // handles type 1 only
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, ctx) -> true,
                (i, ctx) -> new FlowError(2, "type-2-error"))) // throws type 2
            .build();
        flow.run(0, null);
    }

    @Test
    public void multipleErrorHandlersForDifferentTypes() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .onError(1, (content, ctx) -> "type-1")
            .onError(2, (content, ctx) -> "type-2")
            .throwWhen(new ThrowWhenFlow<>("throw1",
                (i, ctx) -> i < 0,
                (i, ctx) -> new FlowError(1, "neg")))
            .throwWhen(new ThrowWhenFlow<>("throw2",
                (i, ctx) -> i == 0,
                (i, ctx) -> new FlowError(2, "zero")))
            .pure(new PureFunction<>("ok", (i, ctx) -> "positive:" + i))
            .build();
        assertEquals("type-1", flow.run(-1, null));
        assertEquals("type-2", flow.run(0, null));
        assertEquals("positive:5", flow.run(5, null));
    }

    // ---- UnknownErrorHandler ------------------------------------------

    @Test
    public void unknownErrorHandlerCatchesRuntimeExceptions() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .onUnknownError((e, ctx) -> "caught: " + e.getMessage())
            .pure(new PureFunction<>("crash", (i, ctx) -> {
                throw new IllegalArgumentException("bad arg: " + i);
            }))
            .build();
        assertEquals("caught: bad arg: 42", flow.run(42, null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownErrorsPropagateWithoutHandler() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("crash", (i, ctx) -> {
                throw new IllegalArgumentException("boom");
            }))
            .build();
        flow.run(0, null);
    }

    @Test
    public void knownErrorHandlerTakesPrecedenceOverUnknownHandler() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .onError(1, (content, ctx) -> "known")
            .onUnknownError((e, ctx) -> "unknown")
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, ctx) -> true,
                (i, ctx) -> new FlowError(1, "data")))
            .build();
        assertEquals("known", flow.run(0, null)); // known handler wins
    }

    // ---- ThrowWhenFlow edge cases -------------------------------------

    @Test
    public void throwWhenPassesThroughWhenFalse() {
        ThrowWhenFlow<Integer, Object> tw = new ThrowWhenFlow<>(
            "never", (i, ctx) -> false,
            (i, ctx) -> new FlowError(1, "never-reached"));
        assertEquals(Integer.valueOf(5), tw.run(5, null));
    }

    @Test
    public void throwWhenWithComplexCondition() {
        AtomicInteger counter = new AtomicInteger(0);
        ThrowWhenFlow<String, AtomicInteger> tw = new ThrowWhenFlow<>(
            "throw-on-blank",
            (s, c) -> { c.incrementAndGet(); return s == null || s.isBlank(); },
            (s, c) -> new FlowError(1, "blank string"));
        assertEquals("hello", tw.run("hello", counter));
        assertEquals(1, counter.get());
    }

    // ---- Error in sub-flow propagation --------------------------------

    @Test
    public void errorInSubFlowPropagatesToParentHandler() {
        Flow<Integer, String, Object> subFlow = new FlowMaker<Integer, String, Object>("sub")
            .flowBuilder()
            .pure(new PureFunction<>("crash", (i, ctx) -> {
                throw new IllegalArgumentException("sub-error");
            }))
            .build();

        Flow<Integer, String, Object> parent = new FlowMaker<Integer, String, Object>("parent")
            .flowBuilder()
            .onUnknownError((e, ctx) -> "parent-caught: " + e.getMessage())
            .flow(subFlow)
            .build();

        assertEquals("parent-caught: sub-error", parent.run(1, null));
    }

    @Test
    public void flowErrorFromThrowWhenInSubFlowPropagatesToParent() {
        Flow<Integer, String, Object> subFlow = new FlowMaker<Integer, String, Object>("sub")
            .flowBuilder()
            .pure(new PureFunction<>("pass", (i, ctx) -> i))
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, ctx) -> true,
                (i, ctx) -> new FlowError(1, "sub-throw")))
            .build();

        Flow<Integer, String, Object> parent = new FlowMaker<Integer, String, Object>("parent")
            .flowBuilder()
            .onError(1, (content, ctx) -> "parent-handled: " + content)
            .flow(subFlow)
            .build();

        assertEquals("parent-handled: sub-throw", parent.run(1, null));
    }
}