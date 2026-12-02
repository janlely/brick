package io.github.janlely.brick.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * A switch-case branch implemented as a flow.
 *
 * @param <I> input type
 * @param <O> output type
 * @param <C> context type
 * @param <P> pattern (case value) type
 */
public class CaseBranch<I, O, C, P> implements IMultiBranchFlow<I, O, C, P> {

    private final Map<P, SubFlow.ISubFlow<I, O, C>> flowMap = new HashMap<>();
    private final BiFunction<I, C, P> caseValueFunc;
    private final String desc;

    /**
     * @param desc          human-readable description
     * @param caseValueFunc function that produces the case discriminator value
     * @param flows         the case branches
     */
    @SafeVarargs
    public CaseBranch(String desc,
                      BiFunction<I, C, P> caseValueFunc,
                      CaseFlow<I, O, C, P>... flows) {
        this.desc = desc;
        this.caseValueFunc = caseValueFunc;
        for (CaseFlow<I, O, C, P> flow : flows) {
            for (P p : flow.getValue()) {
                flowMap.put(p, flow.getFlow());
            }
        }
    }

    @Override
    public String getFlowName() {
        return IMultiBranchFlow.super.getFlowName() + ":CaseBranch";
    }

    @Override
    public P pattern(I input, C context) {
        return caseValueFunc.apply(input, context);
    }

    @Override
    public SubFlow.ISubFlow<I, O, C> select(P value) {
        SubFlow.ISubFlow<I, O, C> flow = flowMap.get(value);
        if (flow == null) {
            throw new IllegalStateException(
                "No case branch found for value: " + value);
        }
        return flow;
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        FlowDoc<I, O, C> flowDoc = new FlowDoc<>(desc, FlowType.BRANCH, getFlowName());
        for (Flow<I, O, C> flow : flowMap.values()) {
            flowDoc.add(flow.getFlowDoc());
        }
        return flowDoc;
    }
}