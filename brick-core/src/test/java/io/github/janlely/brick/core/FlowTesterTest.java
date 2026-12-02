package io.github.janlely.brick.core;

import io.github.janlely.brick.core.test.FlowTester;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class FlowTesterTest {

    @Test
    public void testSingleUnitPasses() {
        UnitFunction<Void, String, Object> func = (input, ctx) -> "hello";
        boolean passed = FlowTester.<Void, String, Object>create()
            .linkUnit(func)
            .pass(s -> s.equals("hello"))
            .build()
            .run(null, null);
        assertTrue(passed);
    }

    @Test
    public void testSingleUnitFails() {
        UnitFunction<Void, String, Object> func = (input, ctx) -> "hello";
        boolean passed = FlowTester.<Void, String, Object>create()
            .linkUnit(func)
            .pass(s -> s.equals("world"))
            .build()
            .run(null, null);
        assertFalse(passed);
    }

    @Test
    public void testChainedUnits() {
        UnitFunction<Integer, Integer, Object> add1 = (i, ctx) -> i + 1;
        UnitFunction<Integer, Integer, Object> doubleIt = (i, ctx) -> i * 2;
        boolean passed = FlowTester.<Integer, Integer, Object>create()
            .linkUnit(add1)
            .linkUnit(doubleIt)
            .pass(i -> i == 6)
            .build()
            .run(2, null);  // (2+1)*2 = 6
        assertTrue(passed);
    }

    @Test
    public void testForFlowPasses() {
        Flow<Integer, String, Object> flow =
            FlowHelper.fromPure(new PureFunction<>("f", (i, ctx) -> "x" + i));
        boolean passed = FlowTester.forFlow(flow, "x5"::equals).run(5, null);
        assertTrue(passed);
    }

    @Test
    public void testFlowWithContext() {
        AtomicInteger ctx = new AtomicInteger(0);
        Flow<Void, Integer, AtomicInteger> flow = FlowHelper.fromPure(
            new PureFunction<>("counter", (i, c) -> c.incrementAndGet()));
        boolean passed = FlowTester.forFlow(flow, i -> i == 1).run(null, ctx);
        assertTrue(passed);
    }
}