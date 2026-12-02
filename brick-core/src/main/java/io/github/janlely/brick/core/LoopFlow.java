package io.github.janlely.brick.core;

import java.util.function.BiFunction;

/**
 * A loop flow. Executes {@code innerFlow} repeatedly while {@code loopCond}
 * returns true, updating the input after each iteration.
 *
 * @param <I> the input type
 * @param <O> the output type
 * @param <C> the context type
 */
public class LoopFlow<I, O, C> implements Flow<I, O, C> {

    private final Flow<I, O, C> innerFlow;
    private final BiFunction<I, C, Boolean> loopCond;
    private final InputUpdater<I, O, C> inputUpdater;
    private final BiFunction<I, C, O> defaultValue;
    private final String desc;

    /**
     * @param desc         human-readable description
     * @param defaultValue value returned if the loop never executes
     * @param loopCond     continue-while-true condition
     * @param inputUpdater produces the next iteration's input
     * @param innerFlow    the body of the loop
     */
    public LoopFlow(String desc,
                    BiFunction<I, C, O> defaultValue,
                    BiFunction<I, C, Boolean> loopCond,
                    InputUpdater<I, O, C> inputUpdater,
                    Flow<I, O, C> innerFlow) {
        if (!(innerFlow instanceof SubFlow.ISubFlow)) {
            throw new IllegalArgumentException(
                "innerFlow must be built via FlowMaker or FlowHelper, got: " +
                innerFlow.getClass().getSimpleName());
        }
        this.innerFlow = innerFlow;
        this.defaultValue = defaultValue;
        this.loopCond = loopCond;
        this.inputUpdater = inputUpdater;
        this.desc = desc;
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        FlowDoc<I, O, C> flowDoc = new FlowDoc<>(desc, FlowType.LOOP, getFlowName());
        flowDoc.add(innerFlow.getFlowDoc());
        return flowDoc;
    }

    @Override
    public String getFlowName() {
        return LoopFlow.class.getSimpleName();
    }

    @Override
    public O run(I input, C context) {
        I i = input;
        O o = defaultValue.apply(input, context);
        while (loopCond.apply(i, context)) {
            o = innerFlow.run(i, context);
            i = inputUpdater.update(i, o, context);
        }
        return o;
    }

    /**
     * Updates the input for the next loop iteration.
     */
    public interface InputUpdater<I, O, C> {
        I update(I input, O output, C context);
    }
}