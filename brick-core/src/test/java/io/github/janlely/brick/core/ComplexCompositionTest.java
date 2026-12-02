package io.github.janlely.brick.core;

import io.github.janlely.brick.common.utils.F;
import io.github.janlely.brick.core.exception.FlowError;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * Complex integration tests covering multi-step flows with mixed
 * step types, context propagation, error recovery, and composition.
 */
public class ComplexCompositionTest {

    // ---- Multi-step chain with context mutation -----------------------

    @Test
    public void contextMutatedByLocalIsVisibleToLaterSteps() {
        Flow<Void, String, AtomicInteger> flow =
            new FlowMaker<Void, String, AtomicInteger>("test")
                .flowBuilder()
                .pure(new PureFunction<>("init", (i, c) -> "start"))
                .local(new ModifyContext<>("set", (i, c) -> c.set(100)))
                .pure(new PureFunction<>("read", (i, c) -> i + ":" + c.get()))
                .build();
        assertEquals("start:100", flow.run(null, new AtomicInteger(0)));
    }

    @Test
    public void contextMutationBeforeBranchIsVisibleInBothPaths() {
        AtomicReference<String> seen = new AtomicReference<>();

        Flow<Integer, String, AtomicInteger> flow =
            new FlowMaker<Integer, String, AtomicInteger>("test")
                .flowBuilder()
                .local(new ModifyContext<>("inc", (i, c) -> c.incrementAndGet()))
                .branch(new YesNoBranch<>("positive?",
                    (i, c) -> i > 0,
                    FlowHelper.fromPure(new PureFunction<>("yes", (i, c) ->
                        "yes:c=" + c.get())),
                    FlowHelper.fromPure(new PureFunction<>("no", (i, c) ->
                        "no:c=" + c.get()))))
                .build();

        assertEquals("yes:c=1", flow.run(5, new AtomicInteger(0)));
        assertEquals("no:c=1", flow.run(-5, new AtomicInteger(0)));
    }

    // ---- Multiple sub-flows at different levels -----------------------

    @Test
    public void deeplyNestedSubFlows() {
        Flow<Integer, Integer, Object> leaf = new FlowMaker<Integer, Integer, Object>("leaf")
            .flowBuilder()
            .pure(new PureFunction<>("add1", (i, ctx) -> i + 1))
            .build();

        Flow<Integer, Integer, Object> mid = new FlowMaker<Integer, Integer, Object>("mid")
            .flowBuilder()
            .flow(leaf)
            .pure(new PureFunction<>("double", (i, ctx) -> i * 2))
            .build();

        Flow<Integer, Integer, Object> root = new FlowMaker<Integer, Integer, Object>("root")
            .flowBuilder()
            .pure(new PureFunction<>("add10", (i, ctx) -> i + 10))
            .flow(mid)
            .build();

        // 5 + 10 = 15, 15 + 1 = 16, 16 * 2 = 32
        assertEquals(Integer.valueOf(32), root.run(5, null));
    }

    // ---- Branch containing sub-flows ----------------------------------

    @Test
    public void branchWithComplexSubFlows() {
        Flow<String, Integer, Object> processFlow = new FlowMaker<String, Integer, Object>("process")
            .flowBuilder()
            .pure(new PureFunction<>("len", (i, ctx) -> i.length()))
            .pure(new PureFunction<>("double", (i, ctx) -> i * 2))
            .build();

        Flow<String, Integer, Object> defaultFlow = FlowHelper.fromConst(0);

        Flow<String, Integer, Object> main = new FlowMaker<String, Integer, Object>("main")
            .flowBuilder()
            .branch(new YesNoBranch<>("non-empty?",
                (s, ctx) -> s != null && !s.isEmpty(),
                processFlow,
                defaultFlow))
            .build();

        assertEquals(Integer.valueOf(10), main.run("hello", null)); // len=5, *2
        assertEquals(Integer.valueOf(0), main.run("", null));       // empty -> const 0
        assertEquals(Integer.valueOf(0), main.run(null, null));     // null -> const 0
    }

    // ---- Loop with context accumulation ------------------------------

    @Test
    public void loopAccumulatesInContext() {
        Flow<Integer, String, java.util.List<Integer>> flow =
            new FlowMaker<Integer, String, java.util.List<Integer>>("test")
                .flowBuilder()
                .loop(new LoopFlow<>("accumulate",
                    F.constBi("empty"),
                    (i, c) -> i > 0,
                    (input, output, c) -> {
                        c.add(input);
                        return input - 1;
                    },
                    FlowHelper.fromPure(new PureFunction<>("to-s", (i, c) -> String.valueOf(i)))))
                .pure(new PureFunction<>("summary", (i, c) -> "acc=" + c))
                .build();

        List<Integer> ctx = new ArrayList<>();
        assertEquals("acc=[3, 2, 1]", flow.run(3, ctx));
    }

    // ---- Abort followed by normal steps (abort not triggered) --------

    @Test
    public void abortNotTriggeredWhenConditionFalse() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .abort(new AbortWhenFlow<>("abort-if-zero",
                (i, ctx) -> i == 0,
                FlowHelper.fromConst("zero")))
            .abort(new AbortWhenFlow<>("abort-if-negative",
                (i, ctx) -> i < 0,
                FlowHelper.fromConst("negative")))
            .pure(new PureFunction<>("to-string", (i, ctx) -> "=" + i))
            .build();

        assertEquals("=5", flow.run(5, null));     // no abort, pure1 + pure2
        assertEquals("zero", flow.run(0, null));     // first abort
        assertEquals("negative", flow.run(-1, null)); // second abort
    }

    // ---- Multiple async flows -----------------------------------------

    @Test
    public void multipleAsyncFlowsFireAndForget() throws Exception {
        AtomicInteger async1Calls = new AtomicInteger(0);
        AtomicInteger async2Calls = new AtomicInteger(0);

        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .asyncExecutor(Executors.newFixedThreadPool(2))
            .flowBuilder()
            .pure(new PureFunction<>("main", (i, c) -> "main-result"))
            .async(new FlowMaker<String, Void, Object>("async1")
                .flowBuilder()
                .effect(new SideEffect<>("fire1", (i, c) -> {
                    async1Calls.incrementAndGet();
                    return null;
                }))
                .build())
            .async(new FlowMaker<String, Void, Object>("async2")
                .flowBuilder()
                .effect(new SideEffect<>("fire2", (i, c) -> {
                    async2Calls.incrementAndGet();
                    return null;
                }))
                .build())
            .build();

        assertEquals("main-result", flow.run(null, null));
        // Give async tasks time to execute
        Thread.sleep(200);
        assertEquals(1, async1Calls.get());
        assertEquals(1, async2Calls.get());
    }

    // ---- Error handler + abort interaction ----------------------------

    @Test
    public void errorBeforeAbortGoesToHandler() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .onError(1, (content, ctx) -> "handled")
            .throwWhen(new ThrowWhenFlow<>("throw",
                (i, ctx) -> i < 0,
                (i, ctx) -> new FlowError(1, "negative")))
            .abort(new AbortWhenFlow<>("abort-on-zero",
                (i, ctx) -> i == 0,
                FlowHelper.fromConst("zero-aborted")))
            .build();

        assertEquals("handled", flow.run(-1, null));
        assertEquals("zero-aborted", flow.run(0, null));
    }

    // ---- CaseBranch in Builder with sub-flows -------------------------

    @Test
    public void caseBranchWithSubFlowsInBuilder() {
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("add1", (i, ctx) -> i + 1))
            .branch(new CaseBranch<>("switch",
                (i, ctx) -> i % 2,
                new CaseFlow<>(Set.of(0),
                    new FlowMaker<Integer, String, Object>("even-branch")
                        .flowBuilder()
                        .pure(new PureFunction<>("even", (i, ctx) -> "even:" + i))
                        .build()),
                new CaseFlow<>(Set.of(1),
                    new FlowMaker<Integer, String, Object>("odd-branch")
                        .flowBuilder()
                        .pure(new PureFunction<>("odd", (i, ctx) -> "odd:" + i))
                        .build())))
            .build();

        // 2+1=3, 3%2=1 -> odd:3
        assertEquals("odd:3", flow.run(2, null));
        // 3+1=4, 4%2=0 -> even:4
        assertEquals("even:4", flow.run(3, null));
    }

    // ---- Full pipeline: pure -> branch -> foldl -> loop --------------

    @Test
    public void fullPipelineMixOfAllStepTypes() {
        // A complex flow that:
        // 1. Takes a list of integers
        // 2. Filters positive/negative via branch
        // 3. Folds to sum
        // 4. Loops from sum down to 0

        Flow<List<Integer>, String, Object> flow =
            new FlowMaker<List<Integer>, String, Object>("pipeline")
                .flowBuilder()
                .branch(new YesNoBranch<>("all-positive?",
                    (list, ctx) -> list.stream().allMatch(i -> i > 0),
                    FlowHelper.fromPure(new PureFunction<>("pass", (list, ctx) -> list)),
                    FlowHelper.fromConst(List.<Integer>of())))
                .foldl(new FoldlFlow<>("sum", 0,
                    FlowHelper.fromPure(new PureFunction<>("add", (pair, ctx) ->
                        io.github.janlely.brick.common.types.Pair.getLeft(pair) +
                        io.github.janlely.brick.common.types.Pair.getRight(pair)))))
                .loop(new LoopFlow<>("countdown",
                    F.constBi("0"),
                    (i, ctx) -> i > 0,
                    (input, output, ctx) -> input - 1,
                    FlowHelper.fromPure(new PureFunction<>("tick", (i, ctx) -> "tick-" + i))))
                .build();

        assertEquals("tick-1", flow.run(List.of(1, 2), null));  // sum=3, loop: 3->"tick-3", 2->"tick-2", 1->"tick-1"
    }

    // ---- Stream types with MapReduce for chaining --------------------

    @Test
    public void chainOutputIntoMapReduce() {
        Flow<Void, Integer, Object> flow = new FlowMaker<Void, Integer, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("make-list", (i, ctx) -> List.of(1, 2, 3, 4)))
            .mapReduce(new MapReduceFlow<List<Integer>, Integer, Object, Integer, Integer, Object>(
                "sum-squares",
                (list, ctx) -> list.stream().map(j -> j * 2),
                (list, ctx) -> ctx,
                c -> Collectors.summingInt(j -> j),
                FlowHelper.fromPure(new PureFunction<>("id", (x, ctx) -> x))))
            .build();

        // List [1,2,3,4] -> stream [2,4,6,8] -> sum = 20
        assertEquals(Integer.valueOf(20), flow.run(null, null));
    }

    // ---- Verify order independence (each step's output is next step's input)

    @Test
    public void stepOrderIsPreserved() {
        List<String> log = new ArrayList<>();
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("s1", (i, c) -> { log.add("s1-in:" + i); return "A"; }))
            .pure(new PureFunction<>("s2", (i, c) -> { log.add("s2-in:" + i); return i + "B"; }))
            .pure(new PureFunction<>("s3", (i, c) -> { log.add("s3-in:" + i); return i + "C"; }))
            .build();

        assertEquals("ABC", flow.run(null, null));
        assertEquals("s1-in:null", log.get(0));
        assertEquals("s2-in:A", log.get(1));
        assertEquals("s3-in:AB", log.get(2));
    }
}