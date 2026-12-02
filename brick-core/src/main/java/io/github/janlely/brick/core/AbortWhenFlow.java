package io.github.janlely.brick.core;

import io.github.janlely.brick.common.types.Either;

import java.util.function.BiFunction;

/**
 * An early-return checkpoint: if the condition is met, the entire flow exits
 * with the value produced by the abort-flow.
 *
 * @param <I> the input type at this point in the chain
 * @param <O> the abort output type (must match the enclosing flow's final output type)
 * @param <C> the context type
 */
public class AbortWhenFlow<I, O, C> implements SubFlow.ISubFlow<I, Either<I, O>, C> {

    private final String desc;
    private final BiFunction<I, C, Boolean> condChecker;
    private final Flow<I, O, C> abortFlow;

    /**
     * @param desc        human-readable description
     * @param condChecker predicate: should we abort?
     * @param abortFlow   the flow that produces the abort value
     */
    public AbortWhenFlow(String desc,
                         BiFunction<I, C, Boolean> condChecker,
                         Flow<I, O, C> abortFlow) {
        if (!(abortFlow instanceof SubFlow.ISubFlow)) {
            throw new IllegalArgumentException(
                "abortFlow must be built via FlowMaker or FlowHelper, got: " +
                abortFlow.getClass().getSimpleName());
        }
        this.desc = desc;
        this.abortFlow = abortFlow;
        this.condChecker = condChecker;
    }

    @Override
    public FlowDoc<I, Either<I, O>, C> getFlowDoc() {
        FlowDoc<I, Either<I, O>, C> flowDoc = new FlowDoc<>(desc, FlowType.ABORT, getFlowName());
        flowDoc.add(abortFlow.getFlowDoc());
        return flowDoc;
    }

    @Override
    public Either<I, O> run(I input, C context) {
        return condChecker.apply(input, context)
            ? Either.right(abortFlow.run(input, context))
            : Either.left(input);
    }

    @Override
    public String getFlowName() {
        return SubFlow.ISubFlow.super.getFlowName() + ":AbortWhenFlow";
    }

    @Override
    public boolean isEnd() {
        return true;
    }
}