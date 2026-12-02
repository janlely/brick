package io.github.janlely.brick.core;

import io.github.janlely.brick.common.types.Either;
import io.github.janlely.brick.common.utils.F;
import io.github.janlely.brick.core.exception.FlowError;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class FlowUnitTest {

    private static final Object CTX = new Object(); // context placeholder

    // ---- PureFunction ---------------------------------------------------

    @Test
    public void pureFunctionExecutesAndReturnsOutput() {
        PureFunction<Integer, String, Object> pure =
            new PureFunction<>("to-string", (input, ctx) -> "value=" + input);
        assertEquals("value=5", pure.run(5, CTX));
    }

    @Test
    public void pureFunctionHasCorrectFlowDoc() {
        PureFunction<Integer, String, Object> pure =
            new PureFunction<>("my step", (input, ctx) -> "ok");
        FlowDoc<Integer, String, Object> doc = pure.getFlowDoc();
        assertEquals(FlowType.PURE_FUNCTION, doc.flowType);
        assertEquals("my step", doc.desc);
    }

    // ---- SideEffect -----------------------------------------------------

    @Test
    public void sideEffectExecutesAndReturnsOutput() {
        AtomicInteger called = new AtomicInteger(0);
        SideEffect<String, Integer, Object> effect =
            new SideEffect<>("side-effect", (input, ctx) -> {
                called.incrementAndGet();
                return input.length();
            });
        assertEquals(Integer.valueOf(5), effect.run("hello", CTX));
        assertEquals(1, called.get());
    }

    // ---- YesNoBranch ----------------------------------------------------

    @Test
    public void yesNoBranchTakesYesPath() {
        YesNoBranch<Integer, String, Object> branch = new YesNoBranch<>(
            "even-or-odd",
            (i, ctx) -> i % 2 == 0,
            FlowHelper.fromPure(new PureFunction<>("yes", (i, ctx) -> "even")),
            FlowHelper.fromPure(new PureFunction<>("no", (i, ctx) -> "odd")));
        assertEquals("even", branch.run(2, CTX));
        assertEquals("odd", branch.run(3, CTX));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Test(expected = IllegalArgumentException.class)
    public void yesNoBranchRejectsNonSubFlow() {
        Flow rawFlow = new Flow() {
            @Override public FlowDoc getFlowDoc() { return null; }
            @Override public String getFlowName() { return "raw"; }
            @Override public Object run(Object i, Object c) { return i; }
        };
        new YesNoBranch<>("bad",
            (i, ctx) -> true,
            rawFlow,
            FlowHelper.fromPure(new PureFunction<>("ok", (i, ctx) -> "ok")));
    }

    // ---- LoopFlow -------------------------------------------------------

    @Test
    public void loopExecutesUntilConditionFalse() {
        LoopFlow<Integer, String, Object> loop = new LoopFlow<>(
            "countdown", F.constBi("0"),
            (i, ctx) -> i > 0,
            (input, output, ctx) -> input - 1,
            FlowHelper.fromPure(new PureFunction<>("to-string", (i, ctx) -> String.valueOf(i))));
        assertEquals("1", loop.run(3, CTX));  // 3->"3", 2->"2", 1->"1", 0->stop, returns "1"
    }

    @Test
    public void loopReturnsDefaultWhenConditionInitiallyFalse() {
        LoopFlow<Integer, String, Object> loop = new LoopFlow<>(
            "never-runs", F.constBi("default"),
            (i, ctx) -> false,
            (input, output, ctx) -> input - 1,
            FlowHelper.fromPure(new PureFunction<>("to-string", (i, ctx) -> String.valueOf(i))));
        assertEquals("default", loop.run(5, CTX));
    }

    // ---- AbortWhenFlow --------------------------------------------------

    @Test
    public void abortReturnsLeftWhenConditionFalse() {
        AbortWhenFlow<Integer, String, Object> abort = new AbortWhenFlow<>(
            "abort-if-zero",
            (i, ctx) -> i == 0,
            FlowHelper.fromConst("aborted"));
        Either<Integer, String> result = abort.run(5, CTX);
        assertTrue(Either.isLeft(result));
        assertEquals(Integer.valueOf(5), Either.getLeft(result));
    }

    @Test
    public void abortReturnsRightWhenConditionTrue() {
        AbortWhenFlow<Integer, String, Object> abort = new AbortWhenFlow<>(
            "abort-if-zero",
            (i, ctx) -> i == 0,
            FlowHelper.fromConst("aborted"));
        Either<Integer, String> result = abort.run(0, CTX);
        assertTrue(Either.isRight(result));
        assertEquals("aborted", Either.getRight(result));
    }

    // ---- ThrowWhenFlow --------------------------------------------------

    @Test
    public void throwWhenPassesThroughWhenConditionFalse() {
        ThrowWhenFlow<Integer, Object> throwWhen = new ThrowWhenFlow<>(
            "throw-on-negative",
            (i, ctx) -> i < 0,
            (i, ctx) -> new FlowError(1, "negative: " + i));
        assertEquals(Integer.valueOf(5), throwWhen.run(5, CTX));
    }

    @Test(expected = FlowError.class)
    public void throwWhenThrowsWhenConditionTrue() {
        ThrowWhenFlow<Integer, Object> throwWhen = new ThrowWhenFlow<>(
            "throw-on-negative",
            (i, ctx) -> i < 0,
            (i, ctx) -> new FlowError(1, "negative: " + i));
        throwWhen.run(-1, CTX);
    }

    // ---- ModifyContext --------------------------------------------------

    @Test
    public void modifyContextMutatesContextInPlace() {
        AtomicInteger counter = new AtomicInteger(0);
        ModifyContext<String, AtomicInteger> mod = new ModifyContext<>(
            "increment", (input, ctx) -> ctx.incrementAndGet());
        String result = mod.run("hello", counter);
        assertEquals("hello", result);
        assertEquals(1, counter.get());
    }

    // ---- FlowHelper -----------------------------------------------------

    @Test
    public void fromPureReturnsSubFlow() {
        Flow<Integer, String, Object> flow = FlowHelper.fromPure(
            new PureFunction<>("f", (i, ctx) -> "x" + i));
        assertTrue(flow instanceof SubFlow.ISubFlow);
        assertEquals("x5", flow.run(5, CTX));
    }

    @Test
    public void fromConstReturnsConstant() {
        Flow<Integer, String, Object> flow = FlowHelper.fromConst("constant");
        assertEquals("constant", flow.run(42, CTX));
    }
}