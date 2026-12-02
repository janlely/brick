package io.github.janlely.brick.common.utils;

import org.junit.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class StreamUtilTest {

    @Test
    public void chunkExactDivision() {
        List<List<Integer>> result = StreamUtil.chunk(Stream.of(1, 2, 3, 4, 5, 6), 2)
            .collect(Collectors.toList());
        assertEquals(3, result.size());
        assertEquals(List.of(1, 2), result.get(0));
        assertEquals(List.of(3, 4), result.get(1));
        assertEquals(List.of(5, 6), result.get(2));
    }

    @Test
    public void chunkPartialLastGroup() {
        List<List<Integer>> result = StreamUtil.chunk(Stream.of(1, 2, 3, 4, 5), 2)
            .collect(Collectors.toList());
        assertEquals(3, result.size());
        assertEquals(List.of(1, 2), result.get(0));
        assertEquals(List.of(3, 4), result.get(1));
        assertEquals(List.of(5), result.get(2));
    }

    @Test
    public void chunkSizeOne() {
        List<List<Integer>> result = StreamUtil.chunk(Stream.of(1, 2, 3), 1)
            .collect(Collectors.toList());
        assertEquals(3, result.size());
        assertEquals(List.of(1), result.get(0));
        assertEquals(List.of(2), result.get(1));
        assertEquals(List.of(3), result.get(2));
    }

    @Test
    public void chunkSizeLargerThanStream() {
        List<List<Integer>> result = StreamUtil.chunk(Stream.of(1, 2), 10)
            .collect(Collectors.toList());
        assertEquals(1, result.size());
        assertEquals(List.of(1, 2), result.get(0));
    }

    @Test
    public void chunkEmptyStream() {
        List<List<Integer>> result = StreamUtil.chunk(Stream.<Integer>empty(), 3)
            .collect(Collectors.toList());
        assertTrue(result.isEmpty());
    }

    @Test
    public void chunkSingleElement() {
        List<List<Integer>> result = StreamUtil.chunk(Stream.of(42), 5)
            .collect(Collectors.toList());
        assertEquals(1, result.size());
        assertEquals(List.of(42), result.get(0));
    }

    @Test
    public void chunkWithLargeNumberOfElements() {
        List<Integer> input = java.util.stream.IntStream.range(0, 100)
            .boxed().collect(Collectors.toList());
        List<List<Integer>> result = StreamUtil.chunk(input.stream(), 3)
            .collect(Collectors.toList());
        assertEquals(34, result.size()); // 100 / 3 = 33 remainder 1
        assertEquals(3, result.get(0).size());
        assertEquals(1, result.get(33).size());
    }

    @Test
    public void chunkStreamCannotBeReused() {
        // chunk consumes the stream; verifying it works once
        Stream<String> s = Stream.of("a", "b", "c", "d");
        List<List<String>> result = StreamUtil.chunk(s, 2)
            .collect(Collectors.toList());
        assertEquals(2, result.size());
    }
}