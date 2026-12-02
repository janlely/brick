package io.github.janlely.brick.core.test;

import io.github.janlely.brick.common.types.Either;
import io.github.janlely.brick.core.Flow;
import io.github.janlely.brick.core.UnitFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * A test harness for flows and their individual steps.
 *
 * <p>You can chain multiple {@link UnitFunction}s or {@link Flow}s together
 * and assert on the final output.</p>
 *
 * <pre>{@code
 * boolean passed = new FlowTester<Void, String, Context>()
 *     .linkUnit(flow.getFirstStep())
 *     .linkUnit(flow.getSecondStep())
 *     .pass(s -> s.equals("expected"))
 *     .build()
 *     .run(null, context);
 * }</pre>
 *
 * @param <I> the initial input type
 * @param <O> the final output type
 * @param <C> the context type
 */
public class FlowTester<I, O, C> {

    private final List<Either<Flow<?, ?, C>, UnitFunction<?, ?, C>>> units;
    private final Predicate<O> passCondition;

    private FlowTester(List<Either<Flow<?, ?, C>, UnitFunction<?, ?, C>>> units,
                       Predicate<O> passCondition) {
        this.units = units;
        this.passCondition = passCondition;
    }

    /**
 * Run the test and return whether the pass condition was met.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean run(I input, C context) {
        Object result = input;
        for (Either<Flow<?, ?, C>, UnitFunction<?, ?, C>> unit : units) {
            if (Either.isLeft(unit)) {
                Flow flow = Either.getLeft(unit);
                result = flow.run(result, context);
            } else {
                UnitFunction func = Either.getRight(unit);
                result = func.exec(result, context);
            }
        }
        O output = (O) result;
        return passCondition.test(output);
    }

    /**
     * Create a new, empty FlowTester. Use {@link #linkUnit} or
     * {@link #linkFlow} to start building the test chain.
     */
    public static <I, O, C> FlowTester<I, O, C> create() {
        return new FlowTester<>(List.of(), o -> true);
    }

    /**
     * Start building a test chain, beginning with a {@link UnitFunction}.
     */
    public <T> Builder<I, C, T> linkUnit(UnitFunction<I, T, C> unit) {
        return new Builder<I, C, I>().linkUnit(unit);
    }

    /**
     * Start building a test chain, beginning with a {@link Flow}.
     */
    public <T> Builder<I, C, T> linkFlow(Flow<I, T, C> flow) {
        return new Builder<I, C, I>().linkFlow(flow);
    }

    /**
     * Create a tester for a complete flow with a pass condition.
     */
    public static <I, O, C> FlowTester<I, O, C> forFlow(Flow<I, O, C> flow,
                                                          Predicate<O> passCond) {
        return new FlowTester<>(
            List.of(Either.left(flow)),
            passCond);
    }

    /**
     * Builder for chaining multiple steps.
     */
    public static class Builder<I, C, T> {
        private final List<Either<Flow<?, ?, C>, UnitFunction<?, ?, C>>> units;
        private Predicate<T> passCond;

        private Builder() {
            this.units = new ArrayList<>();
        }

        /**
         * Chain a {@link UnitFunction} after the current step.
         */
        @SuppressWarnings("unchecked")
        public <O1> Builder<I, C, O1> linkUnit(UnitFunction<T, O1, C> unit) {
            units.add(Either.right(unit));
            return (Builder<I, C, O1>) this;
        }

        /**
         * Chain a {@link Flow} after the current step.
         */
        @SuppressWarnings("unchecked")
        public <O1> Builder<I, C, O1> linkFlow(Flow<T, O1, C> flow) {
            units.add(Either.left(flow));
            return (Builder<I, C, O1>) this;
        }

        /**
         * Set the pass/fail condition on the final output.
         */
        public Builder<I, C, T> pass(Predicate<T> passCond) {
            this.passCond = passCond;
            return this;
        }

        /**
         * Build the tester.
         */
        @SuppressWarnings("unchecked")
        public <O> FlowTester<I, O, C> build() {
            return new FlowTester<>(
                List.copyOf(units),
                (Predicate<O>) passCond);
        }
    }
}