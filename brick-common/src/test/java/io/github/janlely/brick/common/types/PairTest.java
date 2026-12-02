package io.github.janlely.brick.common.types;

import org.junit.Test;

import static org.junit.Assert.*;

public class PairTest {

    @Test
    public void getLeftReturnsLeftValue() {
        Pair<String, Integer> p = new Pair<>("hello", 42);
        assertEquals("hello", Pair.getLeft(p));
    }

    @Test
    public void getRightReturnsRightValue() {
        Pair<String, Integer> p = new Pair<>("hello", 42);
        assertEquals(Integer.valueOf(42), Pair.getRight(p));
    }

    @Test
    public void pairWithNullValues() {
        Pair<String, Integer> p = new Pair<>(null, null);
        assertNull(Pair.getLeft(p));
        assertNull(Pair.getRight(p));
    }

    @Test
    public void pairWithSameTypeBothSides() {
        Pair<Integer, Integer> p = new Pair<>(1, 2);
        assertEquals(Integer.valueOf(1), Pair.getLeft(p));
        assertEquals(Integer.valueOf(2), Pair.getRight(p));
    }

    @Test
    public void pairWorksWithComplexTypes() {
        Pair<Either<String, Integer>, java.util.List<String>> p =
            new Pair<>(Either.right(42), java.util.List.of("a", "b"));
        assertTrue(Either.isRight(Pair.getLeft(p)));
        assertEquals(Integer.valueOf(42), Either.getRight(Pair.getLeft(p)));
        assertEquals(2, Pair.getRight(p).size());
    }
}