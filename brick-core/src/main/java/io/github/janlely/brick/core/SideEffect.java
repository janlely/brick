package io.github.janlely.brick.core;

/**
 * A side-effecting computation step.
 *
 * @param <I> input type
 * @param <O> output type
 * @param <C> context type
 */
public class SideEffect<I, O, C> implements ISideEffect<I, O, C> {

    private final String desc;
    private final UnitFunction<I, O, C> unit;

    /**
     * @param desc human-readable description
     * @param unit the side-effecting computation
     */
    public SideEffect(String desc, UnitFunction<I, O, C> unit) {
        this.desc = desc;
        this.unit = unit;
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        return new FlowDoc<>(desc, FlowType.EFFECT, getFlowName());
    }

    @Override
    public O processWithSideEffect(I input, C context) {
        return unit.exec(input, context);
    }

    @Override
    public String getFlowName() {
        return ISideEffect.super.getFlowName() + ":SideEffect";
    }
}