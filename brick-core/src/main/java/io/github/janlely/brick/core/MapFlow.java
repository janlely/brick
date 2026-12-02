package io.github.janlely.brick.core;

import java.util.List;

import static java.util.stream.Collectors.toList;

/**
 * A Map flow: transforms each element in a list using a sub-flow.
 *
 * @param <I> input element type
 * @param <O> output element type
 * @param <C> context type
 */
public class MapFlow<I, O, C> implements Flow<List<I>, List<O>, C> {

    private final String desc;
    private final Flow<I, O, C> mapFunc;

    /**
     * @param desc    human-readable description
     * @param mapFunc the per-element transformation
     */
    public MapFlow(String desc, Flow<I, O, C> mapFunc) {
        this.desc = desc;
        this.mapFunc = mapFunc;
    }

    @Override
    public FlowDoc<List<I>, List<O>, C> getFlowDoc() {
        return new FlowDoc<>(desc, FlowType.MAP_FLOW, getFlowName());
    }

    @Override
    public String getFlowName() {
        return MapFlow.class.getSimpleName();
    }

    @Override
    public List<O> run(List<I> input, C context) {
        return input.stream().map(i -> mapFunc.run(i, context)).collect(toList());
    }
}