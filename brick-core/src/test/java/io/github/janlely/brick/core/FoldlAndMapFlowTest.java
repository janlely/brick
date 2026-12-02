package io.github.janlely.brick.core;

import io.github.janlely.brick.common.types.Pair;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Tests for FoldlFlow and MapFlow.
 */
public class FoldlAndMapFlowTest {

    private static final Object CTX = new Object();

    // ---- FoldlFlow ---------------------------------------------------

    @Test
    public void foldlSumsIntegers() {
        FoldlFlow<Integer, Integer, Object> foldl = new FoldlFlow<>(
            "sum", 0,
            FlowHelper.fromPure(new PureFunction<>("add", (pair, ctx) ->
                Pair.getLeft(pair) + Pair.getRight(pair))));
        assertEquals(Integer.valueOf(10), foldl.run(List.of(1, 2, 3, 4), CTX));
    }

    @Test
    public void foldlWithEmptyListReturnsInit() {
        FoldlFlow<Integer, Integer, Object> foldl = new FoldlFlow<>(
            "empty-sum", 0,
            FlowHelper.fromPure(new PureFunction<>("add", (pair, ctx) ->
                Pair.getLeft(pair) + Pair.getRight(pair))));
        assertEquals(Integer.valueOf(0), foldl.run(List.of(), CTX));
    }

    @Test
    public void foldlConcatenatesStrings() {
        FoldlFlow<String, String, Object> foldl = new FoldlFlow<>(
            "concat", "",
            FlowHelper.fromPure(new PureFunction<>("join", (pair, ctx) ->
                Pair.getLeft(pair) + Pair.getRight(pair))));
        assertEquals("abcdef", foldl.run(List.of("a", "b", "c", "d", "e", "f"), CTX));
    }

    @Test
    public void foldlSingleElement() {
        FoldlFlow<Integer, Integer, Object> foldl = new FoldlFlow<>(
            "single", 100,
            FlowHelper.fromPure(new PureFunction<>("add", (pair, ctx) ->
                Pair.getLeft(pair) + Pair.getRight(pair))));
        assertEquals(Integer.valueOf(142), foldl.run(List.of(42), CTX));
    }

    @Test
    public void foldlInBuilder() {
        Flow<List<Integer>, Integer, Object> flow = new FlowMaker<List<Integer>, Integer, Object>("test")
            .flowBuilder()
            .foldl(new FoldlFlow<>("product", 1,
                FlowHelper.fromPure(new PureFunction<>("mult", (pair, ctx) ->
                    Pair.getLeft(pair) * Pair.getRight(pair)))))
            .build();
        assertEquals(Integer.valueOf(24), flow.run(List.of(2, 3, 4), CTX)); // 1*2*3*4
    }

    @Test(expected = IllegalArgumentException.class)
    public void foldlBuilderRejectsNonFoldl() {
        // Pass a Flow that is not a FoldlFlow
        Flow<Integer, Integer, Object> notFoldl = FlowHelper.fromPure(
            new PureFunction<>("not-foldl", (i, ctx) -> i));
        new FlowMaker<Integer, Integer, Object>("test")
            .flowBuilder()
            .foldl(notFoldl)
            .build();
    }

    // ---- MapFlow -----------------------------------------------------

    @Test
    public void mapTransformsAllElements() {
        MapFlow<Integer, String, Object> map = new MapFlow<>(
            "to-string",
            FlowHelper.fromPure(new PureFunction<>("stringify", (i, ctx) -> "#" + i)));
        assertEquals(List.of("#1", "#2", "#3"), map.run(List.of(1, 2, 3), CTX));
    }

    @Test
    public void mapWithEmptyList() {
        MapFlow<Integer, String, Object> map = new MapFlow<>(
            "to-string",
            FlowHelper.fromPure(new PureFunction<>("stringify", (i, ctx) -> "#" + i)));
        assertTrue(map.run(List.of(), CTX).isEmpty());
    }

    @Test
    public void mapInBuilder() {
        Flow<List<Integer>, List<String>, Object> flow =
            new FlowMaker<List<Integer>, List<String>, Object>("test")
                .flowBuilder()
                .map(new MapFlow<>("to-string",
                    FlowHelper.fromPure(new PureFunction<>("f", (i, ctx) -> "x" + i))))
                .build();
        assertEquals(List.of("x1", "x2"), flow.run(List.of(1, 2), CTX));
    }

    @Test(expected = IllegalArgumentException.class)
    public void mapBuilderRejectsNonMap() {
        Flow<Integer, String, Object> notMap = FlowHelper.fromPure(
            new PureFunction<>("not-map", (i, ctx) -> "x"));
        new FlowMaker<Integer, String, Object>("test")
            .flowBuilder()
            .map(notMap)
            .build();
    }
}