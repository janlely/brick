package io.github.janlely.brick.core;

import io.github.janlely.brick.common.types.Pair;
import org.junit.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Tests for branching flows: CaseBranch, CaseFlow, YesNoBranch edge cases.
 */
public class BranchFlowTest {

    private static final Object CTX = new Object();

    // ---- CaseBranch --------------------------------------------------

    @Test
    public void caseBranchRoutesToCorrectCase() {
        CaseBranch<Integer, String, Object, Integer> branch = new CaseBranch<>(
            "switch-on-remainder",
            (i, ctx) -> i % 3,
            new CaseFlow<>(Set.of(0), FlowHelper.fromConst("zero")),
            new CaseFlow<>(Set.of(1), FlowHelper.fromConst("one")),
            new CaseFlow<>(Set.of(2), FlowHelper.fromConst("two")));
        assertEquals("zero", branch.run(0, CTX));
        assertEquals("one", branch.run(1, CTX));
        assertEquals("two", branch.run(2, CTX));
        assertEquals("zero", branch.run(3, CTX)); // 3%3=0
        assertEquals("one", branch.run(4, CTX));  // 4%3=1
    }

    @Test
    public void caseFlowMultipleValuesMapToSameCase() {
        CaseBranch<Integer, String, Object, Integer> branch = new CaseBranch<>(
            "group-cases",
            (i, ctx) -> i,
            new CaseFlow<>(Set.of(1, 3, 5), FlowHelper.fromConst("odd-small")),
            new CaseFlow<>(Set.of(2, 4, 6), FlowHelper.fromConst("even-small")));
        assertEquals("odd-small", branch.run(1, CTX));
        assertEquals("odd-small", branch.run(3, CTX));
        assertEquals("even-small", branch.run(2, CTX));
        assertEquals("even-small", branch.run(6, CTX));
    }

    @Test(expected = IllegalStateException.class)
    public void caseBranchThrowsOnMissingPattern() {
        CaseBranch<Integer, String, Object, Integer> branch = new CaseBranch<>(
            "limited-cases",
            (i, ctx) -> i,
            new CaseFlow<>(Set.of(1), FlowHelper.fromConst("one")));
        branch.run(99, CTX); // 99 not covered
    }

    @Test
    public void caseBranchInBuilderWorks() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .branch(new CaseBranch<>("switch",
                (i, ctx) -> i,
                new CaseFlow<>(Set.of(0), FlowHelper.fromConst("zero")),
                new CaseFlow<>(Set.of(1), FlowHelper.fromConst("one"))))
            .build();
        assertEquals("zero", flow.run(0, CTX));
        assertEquals("one", flow.run(1, CTX));
    }

    @Test(expected = IllegalArgumentException.class)
    public void caseFlowRejectsNonSubFlow() {
        @SuppressWarnings({"unchecked", "rawtypes"})
        Flow rawFlow = new Flow() {
            @Override public FlowDoc getFlowDoc() { return null; }
            @Override public String getFlowName() { return "raw"; }
            @Override public Object run(Object i, Object c) { return i; }
        };
        new CaseFlow<>(Set.of(1), rawFlow);
    }

    // ---- YesNoBranch edge cases ---------------------------------------

    @Test
    public void yesNoBranchWithComplexCondition() {
        AtomicInteger counter = new AtomicInteger(0);
        YesNoBranch<String, String, AtomicInteger> branch = new YesNoBranch<>(
            "empty-or-not",
            (s, ctx) -> { ctx.incrementAndGet(); return s.isEmpty(); },
            FlowHelper.fromConst("empty"),
            FlowHelper.fromPure(new PureFunction<>("non-empty", (s, ctx) -> "got: " + s)));
        assertEquals("empty", branch.run("", counter));
        assertEquals(1, counter.get());
        assertEquals("got: hello", branch.run("hello", counter));
        assertEquals(2, counter.get());
    }

    @Test
    public void yesNoBranchPassesContextToBothPaths() {
        AtomicInteger counter = new AtomicInteger(0);
        YesNoBranch<Integer, String, AtomicInteger> branch = new YesNoBranch<>(
            "positive?",
            (i, ctx) -> i > 0,
            FlowHelper.fromPure(new PureFunction<>("yes", (i, ctx) -> {
                ctx.incrementAndGet();
                return "positive";
            })),
            FlowHelper.fromPure(new PureFunction<>("no", (i, ctx) -> {
                ctx.addAndGet(10);
                return "non-positive";
            })));
        assertEquals("positive", branch.run(5, counter));
        assertEquals(1, counter.get());
        counter.set(0);
        assertEquals("non-positive", branch.run(-5, counter));
        assertEquals(10, counter.get());
    }

    @Test
    public void yesNoBranchWithSubFlows() {
        Flow<Integer, Integer, Object> yesSub = new FlowMaker<Integer, Integer, Object>("yes")
            .flowBuilder().pure(new PureFunction<>("double", (i, ctx) -> i * 2)).build();
        Flow<Integer, Integer, Object> noSub = new FlowMaker<Integer, Integer, Object>("no")
            .flowBuilder().pure(new PureFunction<>("increment", (i, ctx) -> i + 1)).build();

        Flow<Integer, Integer, Object> flow = new FlowMaker<Integer, Integer, Object>("main")
            .flowBuilder()
            .branch(new YesNoBranch<>("even?", (i, ctx) -> i % 2 == 0, yesSub, noSub))
            .build();
        assertEquals(Integer.valueOf(8), flow.run(4, CTX));   // even -> *2
        assertEquals(Integer.valueOf(6), flow.run(5, CTX));   // odd -> +1
    }
}