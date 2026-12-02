package io.github.janlely.brick.common.types;

import java.util.function.Function;

/**
 * A type-safe sum type representing one of two possible values: Left or Right.
 * Like Either in Haskell, typically Left = error/alternate path, Right = success value.
 *
 * @param <L> the left type
 * @param <R> the right type
 */
public class Either<L, R> {

    private final Object value;
    private final boolean isLeft;

    private Either(Object value, boolean isLeft) {
        this.value = value;
        this.isLeft = isLeft;
    }

    /**
     * Create a Left instance.
     */
    public static <L, R> Either<L, R> left(L left) {
        return new Either<>(left, true);
    }

    /**
     * Create a Right instance.
     */
    public static <L, R> Either<L, R> right(R right) {
        return new Either<>(right, false);
    }

    /**
     * Extract the left value. Throws if this is a Right.
     */
    @SuppressWarnings("unchecked")
    public static <L, R> L getLeft(Either<L, R> either) {
        if (!either.isLeft) {
            throw new IllegalStateException("Either is not a Left value");
        }
        return (L) either.value;
    }

    /**
     * Extract the right value. Throws if this is a Left.
     */
    @SuppressWarnings("unchecked")
    public static <L, R> R getRight(Either<L, R> either) {
        if (either.isLeft) {
            throw new IllegalStateException("Either is not a Right value");
        }
        return (R) either.value;
    }

    /**
     * Returns true if this is a Left.
     */
    public static <L, R> boolean isLeft(Either<L, R> either) {
        return either.isLeft;
    }

    /**
     * Returns true if this is a Right.
     */
    public static <L, R> boolean isRight(Either<L, R> either) {
        return !either.isLeft;
    }

    /**
     * Catamorphism: apply leftFn to the Left value or rightFn to the Right value.
     * @param <T> the result type
     */
    @SuppressWarnings("unchecked")
    public static <L, R, T> T fold(Either<L, R> either, Function<L, T> leftFn, Function<R, T> rightFn) {
        if (either.isLeft) {
            return leftFn.apply((L) either.value);
        }
        return rightFn.apply((R) either.value);
    }

    /**
     * Map over the Right value. Left values pass through unchanged.
     */
    @SuppressWarnings("unchecked")
    public static <L, R, R2> Either<L, R2> map(Either<L, R> either, Function<R, R2> fn) {
        if (either.isLeft) {
            return (Either<L, R2>) either;
        }
        return right(fn.apply((R) either.value));
    }

    /**
     * FlatMap over the Right value (monadic bind).
     */
    @SuppressWarnings("unchecked")
    public static <L, R, R2> Either<L, R2> flatMap(Either<L, R> either, Function<R, Either<L, R2>> fn) {
        if (either.isLeft) {
            return (Either<L, R2>) either;
        }
        return fn.apply((R) either.value);
    }
}