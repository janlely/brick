package io.github.janlely.brick.core;

/**
 * A debug trace point that observes the intermediate value and context
 * without modifying them.
 *
 * <p>Usage:
 * <pre>{@code
 * new FlowMaker<...>("flow")
 *   .flowBuilder()
 *   .pure(...)
 *   .trace(new TraceFlow<>() {
 *       public void trace(SomeType input, Context ctx) {
 *           System.out.println("after step 1: " + input);
 *       }
 *   })
 *   .pure(...)
 *   .build();
 * }</pre>
 *
 * @param <I> the input/output type (unchanged by trace)
 * @param <C> the context type
 */
public interface TraceFlow<I, C> extends Flow<I, I, C> {

    @Override
    default FlowDoc<I, I, C> getFlowDoc() {
        return new FlowDoc<>("trace", FlowType.TRACE_FLOW, getFlowName());
    }

    @Override
    default String getFlowName() {
        return TraceFlow.class.getSimpleName();
    }

    /**
     * Observe (but do not modify) the intermediate value and context.
     */
    void trace(I input, C context);

    @Override
    default I run(I input, C context) {
        trace(input, context);
        return input;
    }
}