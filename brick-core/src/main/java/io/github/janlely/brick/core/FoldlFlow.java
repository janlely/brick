package io.github.janlely.brick.core;

import io.github.janlely.brick.common.types.Pair;

import java.util.List;

/**
 * A fold-left flow, like Haskell's {@code foldl}.
 * Accumulates a result by repeatedly applying a folding function to each
 * element and the current accumulator.
 *
 * @param <I>  the input element type (foldl takes a List&lt;I&gt;)
 * @param <ID> the accumulator / output type (the 'b' in foldl :: (b -&gt; a -&gt; b) -&gt; b -&gt; [a] -&gt; b)
 * @param <C>  the context type
 */
public class FoldlFlow<I, ID, C> implements Flow<List<I>, ID, C> {

    private final String desc;
    private final Flow<Pair<ID, I>, ID, C> foldFunc;
    private final ID init;

    /**
     * @param desc     human-readable description
     * @param init     the initial accumulator value
     * @param foldFlow the folding function: (accumulator, element) -&gt; newAccumulator
     */
    public FoldlFlow(String desc, ID init, Flow<Pair<ID, I>, ID, C> foldFlow) {
        this.desc = desc;
        this.foldFunc = foldFlow;
        this.init = init;
    }

    @Override
    public FlowDoc<List<I>, ID, C> getFlowDoc() {
        return new FlowDoc<>(desc, FlowType.FOLDL_FLOW, getFlowName());
    }

    @Override
    public String getFlowName() {
        return FoldlFlow.class.getSimpleName();
    }

    @Override
    public ID run(List<I> input, C context) {
        ID acc = init;
        for (I i : input) {
            acc = foldFunc.run(new Pair<>(acc, i), context);
        }
        return acc;
    }
}