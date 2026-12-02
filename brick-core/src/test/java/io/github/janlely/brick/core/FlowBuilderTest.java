package io.github.janlely.brick.core;

import io.github.janlely.brick.common.utils.F;
import io.github.janlely.brick.core.exception.FlowError;
import org.junit.Test;

import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Tests for the type-safe FlowMaker.Builder.
 */
public class FlowBuilderTest {

    // ---- Minimal flows ---------------------------------------------------

    @Test
    public void singlePureStep() {
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("step", (i, ctx) -> "done"))
            .build();
        assertEquals("done", flow.run(null, null));
    }

    @Test
    public void twoStepsChainCorrectly() {
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("step1", (i, ctx) -> "hello"))
            .pure(new PureFunction<>("step2", (i, ctx) -> i + " world"))
            .build();
        assertEquals("hello world", flow.run(null, null));
    }

    @Test
    public void effectWorks() {
        AtomicInteger called = new AtomicInteger(0);
        Flow<Void, Integer, Object> flow = new FlowMaker<Void, Integer, Object>("test")
            .flowBuilder()
            .effect(new SideEffect<>("effect", (i, ctx) -> {
                called.incrementAndGet();
                return 42;
            }))
            .build();
        assertEquals(Integer.valueOf(42), flow.run(null, null));
        assertEquals(1, called.get());
    }

    // ---- Sub-flow composition -------------------------------------------

    @Test
    public void nestedSubFlow() {
        Flow<Integer, Integer, Object> subFlow = new FlowMaker<Integer, Integer, Object>("sub")
            .flowBuilder()
            .pure(new PureFunction<>("double", (i, ctx) -> i * 2))
            .build();

        Flow<Integer, Integer, Object> main = new FlowMaker<Integer, Integer, Object>("main")
            .flowBuilder()
            .pure(new PureFunction<>("add1", (i, ctx) -> i + 1))
            .flow(subFlow)
            .build();

        assertEquals(Integer.valueOf(6), main.run(2, null));  // (2+1)*2 = 6
    }

    // ---- Branch ---------------------------------------------------------

    @Test
    public void yesNoBranch() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .branch(new YesNoBranch<>("even?",
                (i, ctx) -> i % 2 == 0,
                FlowHelper.fromConst("even"),
                FlowHelper.fromConst("odd")))
            .build();
        assertEquals("even", flow.run(2, null));
        assertEquals("odd", flow.run(3, null));
    }

    // ---- Error handling -------------------------------------------------

    @Test
    public void errorHandlerCatchesKnownError() {
        AtomicInteger ctx = new AtomicInteger(0);
        Flow<Void, String, AtomicInteger> flow = new FlowMaker<Void, String, AtomicInteger>("test")
            .flowBuilder()
            .onError(1, (content, c) -> "handled: " + content)
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, c) -> true,
                (i, c) -> new FlowError(1, "something wrong")))
            .build();
        assertEquals("handled: something wrong", flow.run(null, ctx));
    }

    @Test(expected = FlowError.class)
    public void unhandledErrorPropagates() {
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, c) -> true,
                (i, c) -> new FlowError(99, "unhandled")))
            .build();
        flow.run(null, null);
    }

    // ---- Abort ----------------------------------------------------------

    @Test
    public void abortReturnsEarly() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .abort(new AbortWhenFlow<>("abort-if-negative",
                (i, ctx) -> i < 0,
                FlowHelper.fromConst("aborted")))
            .pure(new PureFunction<>("not-reached", (i, ctx) -> "normal:" + i))
            .build();
        assertEquals("normal:5", flow.run(5, null));
        assertEquals("aborted", flow.run(-1, null));
    }

    // ---- Loop -----------------------------------------------------------

    @Test
    public void loopCountdown() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .loop(new LoopFlow<>("countdown",
                F.constBi("0"),
                (i, ctx) -> i > 0,
                (input, output, ctx) -> input - 1,
                FlowHelper.fromPure(new PureFunction<>("to-s", (i, ctx) -> String.valueOf(i)))))
            .build();
        assertEquals("1", flow.run(3, null)); // 3->"3", 2->"2", 1->"1", 0->stop -> "1"
    }

    // ---- Local (context mutation) ---------------------------------------

    @Test
    public void localModifiesContext() {
        AtomicInteger ctx = new AtomicInteger(0);
        Flow<Void, String, AtomicInteger> flow = new FlowMaker<Void, String, AtomicInteger>("test")
            .flowBuilder()
            .pure(new PureFunction<>("init", (i, c) -> "start"))
            .local(new ModifyContext<>("inc", (i, c) -> c.incrementAndGet()))
            .pure(new PureFunction<>("read", (i, c) -> i + ":" + c.get()))
            .build();
        assertEquals("start:1", flow.run(null, ctx));
    }

    // ---- Async ----------------------------------------------------------

    @Test
    public void asyncRunsOnExecutor() throws Exception {
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .asyncExecutor(Executors.newSingleThreadExecutor())
            .flowBuilder()
            .pure(new PureFunction<>("main", (i, c) -> "main-result"))
            .async(FlowHelper.fromPure(new PureFunction<>("async-fire", (i, c) -> {
                throw new RuntimeException("should not affect main chain");
            })))
            .build();
        // async flow's result is discarded; main chain returns normally
        assertEquals("main-result", flow.run(null, null));
    }

    // ---- Type safety (compile-time) -------------------------------------

    @Test
    public void multipleTypeTransformations() {
        // I=Void, chain: Void -> String -> Integer -> String -> O=String
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("step1", (i, c) -> "hello"))          // Void -> String
            .pure(new PureFunction<>("step2", (i, c) -> i.length()))        // String -> Integer
            .pure(new PureFunction<>("step3", (i, c) -> "len=" + i))        // Integer -> String
            .build();
        assertEquals("len=5", flow.run(null, null));
    }

    // ---- Revision: type validation ---------------------------------------

    @Test(expected = IllegalArgumentException.class)
    public void branchRejectsNonBranchFlow() {
        new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .branch(FlowHelper.fromPure(new PureFunction<>("not-a-branch", (i, c) -> "x")))
            .build();
    }

    @Test(expected = IllegalStateException.class)
    public void asyncWithoutExecutorThrows() {
        new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .async(FlowHelper.fromPure(new PureFunction<>("async", (i, c) -> "x")))
            .build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void flowWithNonSubFlowThrows() {
        // A raw Flow that is not a SubFlow.ISubFlow
        Flow<Integer, String, Object> notASubFlow = new Flow<>() {
            @Override public FlowDoc<Integer, String, Object> getFlowDoc() { return null; }
            @Override public String getFlowName() { return "raw"; }
            @Override public String run(Integer input, Object context) { return "x"; }
        };
        new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .flow(notASubFlow)
            .build();
    }
}