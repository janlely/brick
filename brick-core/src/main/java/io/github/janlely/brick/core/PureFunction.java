package io.github.janlely.brick.core;

/**
 * A pure (side-effect-free) computation step.
 *
 * @param <I> input type
 * @param <O> output type
 * @param <C> context type
 */
public class PureFunction<I, O, C> implements IPureFunction<I, O, C> {

    private final String desc;
    private final UnitFunction<I, O, C> unit;

    /**
     * @param desc human-readable description
     * @param unit the computation
     */
    public PureFunction(String desc, UnitFunction<I, O, C> unit) {
        this.desc = desc;
        this.unit = unit;
    }

    @Override
    public String getFlowName() {
        return IPureFunction.super.getFlowName() + ":PureFunction";
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        return new FlowDoc<>(desc, FlowType.PURE_FUNCTION, getFlowName());
    }

    @Override
    public O pureCalculate(I input, C context) {
        return unit.exec(input, context);
    }
}