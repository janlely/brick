package io.github.janlely.brick.core;

import java.util.function.BiFunction;

/**
 * An if-else branch implemented as a flow.
 *
 * @param <I> the input type
 * @param <O> the output type
 * @param <C> the context type
 */
public class YesNoBranch<I, O, C> implements IYesNoBranchFlow<I, O, C> {

    private final BiFunction<I, C, Boolean> condChecker;
    private final Flow<I, O, C> yesFlow;
    private final Flow<I, O, C> noFlow;
    private final String desc;

    /**
     * @param desc        human-readable description
     * @param condChecker the branch condition
     * @param yesFlow     the true-branch flow
     * @param noFlow      the false-branch flow
     */
    public YesNoBranch(String desc,
                       BiFunction<I, C, Boolean> condChecker,
                       Flow<I, O, C> yesFlow,
                       Flow<I, O, C> noFlow) {
        if (!(yesFlow instanceof SubFlow.ISubFlow)) {
            throw new IllegalArgumentException(
                "yesFlow must be built via FlowMaker or FlowHelper, got: " +
                yesFlow.getClass().getSimpleName());
        }
        if (!(noFlow instanceof SubFlow.ISubFlow)) {
            throw new IllegalArgumentException(
                "noFlow must be built via FlowMaker or FlowHelper, got: " +
                noFlow.getClass().getSimpleName());
        }
        this.condChecker = condChecker;
        this.yesFlow = yesFlow;
        this.noFlow = noFlow;
        this.desc = desc;
    }

    @Override
    public BiFunction<I, C, Boolean> isYes() {
        return condChecker;
    }

    @Override
    @SuppressWarnings("unchecked")
    public SubFlow.ISubFlow<I, O, C> yes() {
        return (SubFlow.ISubFlow<I, O, C>) yesFlow;
    }

    @Override
    @SuppressWarnings("unchecked")
    public SubFlow.ISubFlow<I, O, C> no() {
        return (SubFlow.ISubFlow<I, O, C>) noFlow;
    }

    @Override
    public String getFlowName() {
        return IYesNoBranchFlow.super.getFlowName() + ":YesNoBranch";
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        FlowDoc<I, O, C> flowDoc = new FlowDoc<>(desc, FlowType.BRANCH, getFlowName());
        flowDoc.add(yesFlow.getFlowDoc());
        flowDoc.add(noFlow.getFlowDoc());
        return flowDoc;
    }
}