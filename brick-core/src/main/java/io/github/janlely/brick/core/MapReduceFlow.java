package io.github.janlely.brick.core;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collector;
import java.util.stream.Stream;

/**
 * A Map-Reduce flow: splits input into a stream of elements, maps each
 * element through a sub-flow, and collects the results.
 *
 * @param <I>  input of the flow
 * @param <O>  output of the flow
 * @param <C>  context of the flow
 * @param <I1> type of each element inside the source stream
 * @param <O1> output type of the mapper flow
 * @param <C1> context type of the mapper flow
 */
public class MapReduceFlow<I, O, C, I1, O1, C1> implements SubFlow.ISubFlow<I, O, C> {

    private final String desc;
    private final BiFunction<I, C, Stream<I1>> sourceFunc;
    private final BiFunction<I, C, C1> contextFunc;
    private final Flow<I1, O1, C1> mapFlow;
    private final Function<C, Collector<O1, ?, O>> collector;

    /**
     * @param desc        human-readable description
     * @param sourceFunc  produces the source stream from input
     * @param contextFunc produces the mapper's context
     * @param collector   collects mapper outputs
     * @param mapFlow     the per-element mapper flow
     */
    public MapReduceFlow(String desc,
                         BiFunction<I, C, Stream<I1>> sourceFunc,
                         BiFunction<I, C, C1> contextFunc,
                         Function<C, Collector<O1, ?, O>> collector,
                         Flow<I1, O1, C1> mapFlow) {
        if (!(mapFlow instanceof SubFlow.ISubFlow)) {
            throw new IllegalArgumentException(
                "mapFlow must be built via FlowMaker or FlowHelper, got: " +
                mapFlow.getClass().getSimpleName());
        }
        this.desc = desc;
        this.sourceFunc = sourceFunc;
        this.contextFunc = contextFunc;
        this.mapFlow = mapFlow;
        this.collector = collector;
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        FlowDoc<I, O, C> flowDoc = new FlowDoc<>(desc, FlowType.SUB_FLOW, getFlowName());
        flowDoc.innerFlowDocs.add(mapFlow.getFlowDoc());
        return flowDoc;
    }

    @Override
    public O run(I input, C context) {
        return sourceFunc.apply(input, context)
            .map(a -> mapFlow.run(a, contextFunc.apply(input, context)))
            .collect(collector.apply(context));
    }

    @Override
    public String getFlowName() {
        return SubFlow.ISubFlow.super.getFlowName() + ":MapReduceFlow";
    }
}