package io.github.janlely.brick.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Tests for TraceFlow and FlowDoc/FlowVisualizer.
 */
public class DebugAndDocTest {

    // ---- TraceFlow ----------------------------------------------------

    @Test
    public void traceObservesIntermediateValue() {
        AtomicInteger observed = new AtomicInteger(-1);
        TraceFlow<Integer, Object> trace = new TraceFlow<>() {
            @Override
            public void trace(Integer input, Object context) {
                observed.set(input);
            }
        };
        Integer result = trace.run(42, null);
        assertEquals(Integer.valueOf(42), result); // pass-through
        assertEquals(42, observed.get());
    }

    @Test
    public void traceInBuilder() {
        AtomicInteger observed = new AtomicInteger(-1);
        Flow<Integer, String, Object> flow = new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("double", (i, ctx) -> i * 2))
            .trace(new TraceFlow<>() {
                @Override
                public void trace(Integer input, Object context) {
                    observed.set(input);
                }
            })
            .pure(new PureFunction<>("to-string", (i, ctx) -> "=" + i))
            .build();
        assertEquals("=10", flow.run(5, null));
        assertEquals(10, observed.get());
    }

    @Test
    public void traceDoesNotAffectFlowResult() {
        Flow<Integer, Integer, Object> flow = new FlowMaker<Integer, Integer, Object>("test")
            .flowBuilder()
            .pure(new PureFunction<>("add1", (i, ctx) -> i + 1))
            .trace(new TraceFlow<>() {
                @Override
                public void trace(Integer input, Object context) {
                    // side-effect but no mutation of flow data
                }
            })
            .pure(new PureFunction<>("add1", (i, ctx) -> i + 1))
            .build();
        assertEquals(Integer.valueOf(7), flow.run(5, null)); // 5+1+1
    }

    @Test
    public void traceObservesContext() {
        AtomicInteger ctxSeen = new AtomicInteger(-1);
        Flow<Void, String, AtomicInteger> flow = new FlowMaker<Void, String, AtomicInteger>("test")
            .flowBuilder()
            .pure(new PureFunction<>("init", (i, c) -> { c.set(99); return "start"; }))
            .trace(new TraceFlow<>() {
                @Override
                public void trace(String input, AtomicInteger ctx) {
                    ctxSeen.set(ctx.get());
                }
            })
            .pure(new PureFunction<>("done", (i, c) -> i))
            .build();
        flow.run(null, new AtomicInteger(0));
        assertEquals(99, ctxSeen.get());
    }

    // ---- FlowDoc -----------------------------------------------------

    @Test
    public void flowDocStoresMetadata() {
        FlowDoc<String, Integer, Object> doc = new FlowDoc<>(
            "my-step", FlowType.PURE_FUNCTION, "PureFunction");
        assertEquals("my-step", doc.desc);
        assertEquals(FlowType.PURE_FUNCTION, doc.flowType);
        assertEquals("PureFunction", doc.flowName);
    }

    @Test
    public void flowDocBuildsTree() {
        FlowDoc<Void, String, Object> parent = new FlowDoc<>(
            "main", FlowType.SUB_FLOW, "FlowMaker");
        FlowDoc<String, Integer, Object> child1 = new FlowDoc<>(
            "step1", FlowType.PURE_FUNCTION, "PureFunction");
        FlowDoc<String, Integer, Object> child2 = new FlowDoc<>(
            "step2", FlowType.EFFECT, "SideEffect");
        parent.add(child1);
        parent.add(child2);
        assertEquals(2, parent.innerFlowDocs.size());
        assertEquals("step1", parent.innerFlowDocs.get(0).desc);
        assertEquals("step2", parent.innerFlowDocs.get(1).desc);
    }

    @Test
    public void flowDocDefaultConstructor() {
        FlowDoc<Void, Void, Object> doc = new FlowDoc<>();
        assertNotNull(doc.innerFlowDocs);
        assertTrue(doc.innerFlowDocs.isEmpty());
    }

    // ---- FlowVisualizer -----------------------------------------------

    @Test
    public void flowVisualizerProducesJson() throws JsonProcessingException {
        Flow<Integer, String, Object> flow = FlowHelper.fromPure(
            new PureFunction<>("my-step", (i, ctx) -> "x" + i));
        String json = FlowVisualizer.toJson(flow);
        assertNotNull(json);
        assertTrue(json.contains("my-step"));
        assertTrue(json.contains("PURE_FUNCTION"));
    }

    @Test
    public void flowVisualizerNestedFlow() throws JsonProcessingException {
        Flow<Void, String, Object> flow = new FlowMaker<Void, String, Object>("main")
            .flowBuilder()
            .pure(new PureFunction<>("outer", (i, ctx) -> "val"))
            .flow(new FlowMaker<String, String, Object>("inner")
                .flowBuilder()
                .pure(new PureFunction<>("inner-step", (i, ctx) -> i.toUpperCase()))
                .build())
            .build();
        String json = FlowVisualizer.toJson(flow);
        assertNotNull(json);
        assertTrue(json.contains("outer"));
        assertTrue(json.contains("inner-step"));
    }

    // ---- FlowType enum -----------------------------------------------

    @Test
    public void flowTypeHasAllValues() {
        assertEquals(12, FlowType.values().length);
    }

    // ---- Flow.getFlowName ---------------------------------------------

    @Test
    public void pureFunctionHasFlowName() {
        PureFunction<Integer, String, Object> p =
            new PureFunction<>("f", (i, ctx) -> "x");
        assertNotNull(p.getFlowName());
        assertFalse(p.getFlowName().isEmpty());
    }

    @Test
    public void sideEffectHasFlowName() {
        SideEffect<Integer, String, Object> s =
            new SideEffect<>("s", (i, ctx) -> "x");
        assertNotNull(s.getFlowName());
        assertFalse(s.getFlowName().isEmpty());
    }
}