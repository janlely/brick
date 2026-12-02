package io.github.janlely.brick.common.types;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class EitherTest {

    @Test
    public void leftIsLeft() {
        Either<String, Integer> e = Either.left("error");
        assertTrue(Either.isLeft(e));
        assertFalse(Either.isRight(e));
    }

    @Test
    public void rightIsRight() {
        Either<String, Integer> e = Either.right(42);
        assertTrue(Either.isRight(e));
        assertFalse(Either.isLeft(e));
    }

    @Test
    public void getLeftReturnsLeftValue() {
        Either<String, Integer> e = Either.left("error");
        assertEquals("error", Either.getLeft(e));
    }

    @Test(expected = IllegalStateException.class)
    public void getLeftOnRightThrows() {
        Either.getLeft(Either.right(42));
    }

    @Test
    public void getRightReturnsRightValue() {
        Either<String, Integer> e = Either.right(42);
        assertEquals(Integer.valueOf(42), Either.getRight(e));
    }

    @Test(expected = IllegalStateException.class)
    public void getRightOnLeftThrows() {
        Either.getRight(Either.left("error"));
    }

    @Test
    public void foldAppliesLeftFunction() {
        Either<String, Integer> e = Either.left("error");
        String result = Either.fold(e, s -> "got left: " + s, i -> "got right: " + i);
        assertEquals("got left: error", result);
    }

    @Test
    public void foldAppliesRightFunction() {
        Either<String, Integer> e = Either.right(42);
        String result = Either.fold(e, s -> "got left: " + s, i -> "got right: " + i);
        assertEquals("got right: 42", result);
    }

    @Test
    public void mapTransformsRight() {
        Either<String, Integer> e = Either.right(21);
        Either<String, Integer> doubled = Either.map(e, i -> i * 2);
        assertTrue(Either.isRight(doubled));
        assertEquals(Integer.valueOf(42), Either.getRight(doubled));
    }

    @Test
    public void mapPassesThroughLeft() {
        Either<String, Integer> e = Either.<String, Integer>left("error");
        Either<String, Integer> mapped = Either.map(e, i -> i * 2);
        assertTrue(Either.isLeft(mapped));
        assertEquals("error", Either.getLeft(mapped));
    }

    @Test
    public void flatMapChainsRights() {
        Either<String, Integer> e = Either.right(10);
        Either<String, Integer> result = Either.flatMap(e,
            i -> i > 0 ? Either.right(i * 2) : Either.left("negative"));
        assertTrue(Either.isRight(result));
        assertEquals(Integer.valueOf(20), Either.getRight(result));
    }

    @Test
    public void flatMapShortCircuitsOnLeft() {
        Either<String, Integer> e = Either.<String, Integer>left("error");
        AtomicInteger called = new AtomicInteger(0);
        Either<String, Integer> result = Either.flatMap(e, i -> {
            called.incrementAndGet();
            return Either.right(i * 2);
        });
        assertTrue(Either.isLeft(result));
        assertEquals("error", Either.getLeft(result));
        assertEquals(0, called.get());
    }
}