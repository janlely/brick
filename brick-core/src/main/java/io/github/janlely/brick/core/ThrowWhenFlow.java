package io.github.janlely.brick.core;

import io.github.janlely.brick.core.exception.FlowError;

import java.util.function.BiFunction;

/**
 * A conditional throw checkpoint: if the condition is met, throws a
 * {@link FlowError} which may be caught by configured error handlers.
 *
 * @param <I> the input type (passed through if no throw)
 * @param <C> the context type
 */
public class ThrowWhenFlow<I, C> implements Flow<I, I, C> {

    private final BiFunction<I, C, Boolean> cond;
    private final BiFunction<I, C, FlowError> exception;
    private final String desc;

    /**
     * @param desc      human-readable description
     * @param cond      when true, the exception is thrown
     * @param exception factory for the FlowError to throw
     */
    public ThrowWhenFlow(String desc,
                         BiFunction<I, C, Boolean> cond,
                         BiFunction<I, C, FlowError> exception) {
        this.desc = desc;
        this.cond = cond;
        this.exception = exception;
    }

    @Override
    public FlowDoc<I, I, C> getFlowDoc() {
        return new FlowDoc<>(desc, FlowType.ABORT, getFlowName());
    }

    @Override
    public String getFlowName() {
        return ThrowWhenFlow.class.getSimpleName();
    }

    @Override
    public I run(I input, C context) {
        if (cond.apply(input, context)) {
            throw exception.apply(input, context);
        }
        return input;
    }
}