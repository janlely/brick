package io.github.janlely.brick.core;

import java.util.function.BiConsumer;

/**
 * Modifies the shared context in place during flow execution.
 * Like Haskell's {@code Reader.local}.
 *
 * @param <I> the input type (passed through unchanged)
 * @param <C> the context type
 */
public class ModifyContext<I, C> implements Flow<I, I, C> {

    private final BiConsumer<I, C> modifier;
    private final String desc;

    /**
     * @param desc     human-readable description
     * @param modifier a consumer that mutates the context in place
     */
    public ModifyContext(String desc, BiConsumer<I, C> modifier) {
        this.desc = desc;
        this.modifier = modifier;
    }

    @Override
    public FlowDoc<I, I, C> getFlowDoc() {
        return new FlowDoc<>(desc, FlowType.CONTEXT_MODIFY, getFlowName());
    }

    @Override
    public String getFlowName() {
        return ModifyContext.class.getSimpleName();
    }

    @Override
    public I run(I input, C context) {
        modify(input, context);
        return input;
    }

    /**
     * Apply the modification to the context (mutates in place).
     */
    public void modify(I input, C context) {
        modifier.accept(input, context);
    }
}