package io.github.janlely.brick.core;

import org.junit.Test;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

/**
 * Tests for MapReduceFlow and CountDownFlow (concurrent/parallel).
 */
public class ParallelFlowTest {

    // ---- MapReduceFlow ------------------------------------------------

    @Test
    public void mapReduceSumsSquares() {
        MapReduceFlow<Void, Integer, Object, Integer, Integer, Object> mr =
            new MapReduceFlow<>(
                "sum-of-squares",
                (input, ctx) -> java.util.stream.Stream.of(1, 2, 3, 4, 5),
                (input, ctx) -> ctx,
                context -> Collectors.reducing(0, i -> i, Integer::sum),
                FlowHelper.fromPure(new PureFunction<>("square", (i, ctx) -> i * i)));
        assertEquals(Integer.valueOf(55), mr.run(null, null)); // 1+4+9+16+25
    }

    @Test
    public void mapReduceWithEmptyStream() {
        MapReduceFlow<Void, Integer, Object, Integer, Integer, Object> mr =
            new MapReduceFlow<>(
                "empty",
                (input, ctx) -> java.util.stream.Stream.empty(),
                (input, ctx) -> ctx,
                context -> Collectors.reducing(0, i -> i, Integer::sum),
                FlowHelper.fromPure(new PureFunction<>("id", (i, ctx) -> i)));
        assertEquals(Integer.valueOf(0), mr.run(null, null));
    }

    @Test
    public void mapReduceInBuilder() {
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("test")
            .flowBuilder()
            .mapReduce(new MapReduceFlow<>(
                "collect-strings",
                (input, ctx) -> java.util.stream.Stream.of("a", "b", "c"),
                (input, ctx) -> ctx,
                context -> Collectors.joining(","),
                FlowHelper.fromPure(new PureFunction<>("upper", (s, ctx) -> s.toUpperCase()))))
            .build();
        assertEquals("A,B,C", flow.run(null, null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void mapReduceRejectsNonSubFlowMapper() {
        @SuppressWarnings({"unchecked", "rawtypes"})
        Flow rawFlow = new Flow() {
            @Override public FlowDoc getFlowDoc() { return null; }
            @Override public String getFlowName() { return "raw"; }
            @Override public Object run(Object i, Object c) { return i; }
        };
        new MapReduceFlow<>("bad",
            (input, ctx) -> java.util.stream.Stream.of(1),
            (input, ctx) -> ctx,
            context -> Collectors.toList(),
            rawFlow);
    }

    // ---- CountDownFlow ------------------------------------------------

    @Test
    public void countDownRunsFlowsConcurrently() throws Exception {
        ExecutorService exec = Executors.newFixedThreadPool(3);
        AtomicInteger a = new AtomicInteger(0);
        AtomicInteger b = new AtomicInteger(0);
        AtomicInteger c = new AtomicInteger(0);

        CountDownFlow<Void, Integer, Integer, Object> countDown = new CountDownFlow<>(
            "concurrent-count",
            1000, exec, 3,
            Collectors.reducing(0, i -> i, Integer::sum),
            FlowHelper.fromPure(new PureFunction<>("a", (i, ctx) -> a.incrementAndGet())),
            FlowHelper.fromPure(new PureFunction<>("b", (i, ctx) -> b.incrementAndGet())),
            FlowHelper.fromPure(new PureFunction<>("c", (i, ctx) -> c.incrementAndGet())));

        Integer result = countDown.run(null, null);
        exec.shutdown();
        exec.awaitTermination(1, TimeUnit.SECONDS);

        assertEquals(1, a.get());
        assertEquals(1, b.get());
        assertEquals(1, c.get());
        // Sum of three 1s = 3
        assertEquals(Integer.valueOf(3), result);
    }

    @Test
    public void countDownWithSingleFlow() {
        ExecutorService exec = Executors.newSingleThreadExecutor();
        CountDownFlow<Void, String, String, Object> countDown = new CountDownFlow<>(
            "single", 1000, exec, 1,
            Collectors.reducing("", s -> s, (s1, s2) -> s1 + s2),
            FlowHelper.fromConst("only"));
        assertEquals("only", countDown.run(null, null));
        exec.shutdown();
    }

    @Test(expected = IllegalArgumentException.class)
    public void countDownZeroCountThrows() {
        new CountDownFlow<>("zero", 1000, null, 0,
            Collectors.reducing(0, i -> 1, Integer::sum));
    }

    @Test(expected = IllegalArgumentException.class)
    public void countDownCountMismatchThrows() {
        new CountDownFlow<>("mismatch", 1000, null, 2,
            Collectors.reducing(0, i -> 1, Integer::sum),
            FlowHelper.<Void, Integer, Object>fromConst(1));
    }

    @Test
    public void countDownInBuilder() throws Exception {
        ExecutorService exec = Executors.newFixedThreadPool(2);
        Flow<Void, Integer, Object> flow = new FlowMaker<Void, Integer, Object>("test")
            .asyncExecutor(exec)
            .flowBuilder()
            .countDown(new CountDownFlow<>("concurrent", 5000, exec, 2,
                Collectors.reducing(0, i -> i, Integer::sum),
                FlowHelper.fromConst(10),
                FlowHelper.fromConst(20)))
            .build();
        assertEquals(Integer.valueOf(30), flow.run(null, null));
        exec.shutdown();
        exec.awaitTermination(1, TimeUnit.SECONDS);
    }
}