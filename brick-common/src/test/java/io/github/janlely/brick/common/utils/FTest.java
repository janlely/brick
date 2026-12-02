package io.github.janlely.brick.common.utils;

import io.github.janlely.brick.common.types.Pair;
import org.junit.Test;

import java.util.function.BiFunction;
import java.util.function.Function;

import static org.junit.Assert.*;

public class FTest {

    // ---- constF ----

    @Test
    public void constFIgnoresInput() {
        Function<Integer, String> f = F.constF("constant");
        assertEquals("constant", f.apply(1));
        assertEquals("constant", f.apply(999));
        assertEquals("constant", f.apply(null));
    }

    // ---- constBi ----

    @Test
    public void constBiIgnoresBothInputs() {
        BiFunction<Integer, String, Double> f = F.constBi(3.14);
        assertEquals(Double.valueOf(3.14), f.apply(1, "hello"));
        assertEquals(Double.valueOf(3.14), f.apply(null, null));
    }

    // ---- first ----

    @Test
    public void firstUsesFirstArgumentOnly() {
        BiFunction<Integer, String, String> f = F.first(i -> "got " + i);
        assertEquals("got 5", f.apply(5, "ignored"));
    }

    // ---- second ----

    @Test
    public void secondUsesSecondArgumentOnly() {
        BiFunction<String, Integer, String> f = F.second(i -> "got " + i);
        assertEquals("got 42", f.apply("ignored", 42));
    }

    // ---- not ----

    @Test
    public void notNegatesPredicate() {
        Function<Integer, Boolean> isEven = i -> i % 2 == 0;
        Function<Integer, Boolean> isOdd = F.not(isEven);
        assertTrue(isOdd.apply(3));
        assertFalse(isOdd.apply(4));
    }

    // ---- uncurry ----

    @Test
    public void uncurryConvertsBiFunctionToPairFunction() {
        BiFunction<Integer, Integer, Integer> sum = (a, b) -> a + b;
        Function<Pair<Integer, Integer>, Integer> uncurried = F.uncurry(sum);
        assertEquals(Integer.valueOf(7), uncurried.apply(new Pair<>(3, 4)));
    }

    // ---- combo (2 functions) ----

    @Test
    public void comboComposesTwoFunctions() {
        Function<Integer, Integer> doubleIt = x -> x * 2;
        Function<Integer, String> toString = x -> "=" + x;
        Function<Integer, String> composed = F.combo(doubleIt, toString);
        assertEquals("=10", composed.apply(5));
    }

    // ---- combo (3 functions) ----

    @Test
    public void comboComposesThreeFunctions() {
        Function<String, Integer> len = String::length;
        Function<Integer, Integer> doubleIt = x -> x * 2;
        Function<Integer, String> toString = x -> "<" + x + ">";
        Function<String, String> composed = F.combo(len, doubleIt, toString);
        assertEquals("<10>", composed.apply("hello")); // len=5, *2=10, <10>
    }

    // ---- combo (4 functions) ----

    @Test
    public void comboComposesFourFunctions() {
        Function<String, Integer> len = String::length;
        Function<Integer, Integer> add1 = x -> x + 1;
        Function<Integer, Integer> doubleIt = x -> x * 2;
        Function<Integer, String> toString = x -> "<" + x + ">";
        Function<String, String> composed = F.combo(len, add1, doubleIt, toString);
        assertEquals("<12>", composed.apply("hello")); // len=5, +1=6, *2=12
    }

    // ---- bimap ----

    @Test
    public void bimapTransformsBothInputs() {
        BiFunction<Integer, Integer, Integer> sum = (a, b) -> a + b;
        Function<String, Integer> parse = Integer::parseInt;
        BiFunction<String, String, Integer> f = F.bimap(sum, parse, parse);
        assertEquals(Integer.valueOf(7), f.apply("3", "4"));
    }

    // ---- Integration: not with combo ----

    @Test
    public void notCombinedWithFunction() {
        Function<Integer, Boolean> isPositive = x -> x > 0;
        Function<Integer, Boolean> isZeroOrNegative = F.not(isPositive);
        assertTrue(isZeroOrNegative.apply(0));
        assertTrue(isZeroOrNegative.apply(-5));
        assertFalse(isZeroOrNegative.apply(1));
    }

    // ---- constF with complex type ----

    @Test
    public void constFWithList() {
        java.util.List<String> value = java.util.List.of("a", "b");
        Function<Object, java.util.List<String>> f = F.constF(value);
        assertSame(value, f.apply("anything"));
    }
}