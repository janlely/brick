package io.github.janlely.brick.core;

import io.github.janlely.brick.common.types.Either;
import io.github.janlely.brick.core.exception.FlowError;
import io.github.janlely.brick.core.exception.KnownErrorHandler;
import io.github.janlely.brick.core.exception.UnknownErrorHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

/**
 * The flow maker — builds a composite {@link Flow} from individual steps
 * with compile-time type checking on the chain of intermediate values.
 *
 * <p>Each Builder step returns a new Builder whose type parameter {@code T}
 * tracks the current intermediate output type.  When you call {@code pure()},
 * {@code effect()}, {@code flow()}, etc., the returned Builder's {@code T}
 * changes to the new output type — so the next step's input type is checked
 * by the compiler.</p>
 *
 * @param <I> the flow's top-level input type
 * @param <O> the flow's final output type (set by the last step before build())
 * @param <C> the shared context type
 */
public class FlowMaker<I, O, C> {

    private static final Logger log = LoggerFactory.getLogger(FlowMaker.class);

    private ExecutorService executor;
    private final String desc;
    private final Map<Integer, KnownErrorHandler<O, C>> errorHandlers;
    private UnknownErrorHandler<O, C> globalErrorHandler;

    /**
     * @param desc human-readable description of this flow
     */
    public FlowMaker(String desc) {
        this.desc = desc;
        this.errorHandlers = new HashMap<>();
    }

    /**
     * @param executor the executor service for async steps
     * @return this
     */
    public FlowMaker<I, O, C> asyncExecutor(ExecutorService executor) {
        this.executor = executor;
        return this;
    }

    /**
     * Start building the flow. The returned Builder's T = I (the input type),
     * since no steps have transformed it yet.
     *
     * @return a new Builder
     */
    public Builder<I, O, C, I> flowBuilder() {
        return new Builder<>(this, (input, ctx) -> input, List.of(), List.of());
    }

    // -- Internal helpers ---------------------------------------------------

    /**
     * Internal signal for abort-based early return. Never exposed to callers.
     */
    private static final class AbortSignal extends RuntimeException {
        final Object abortValue;

        AbortSignal(Object abortValue) {
            super(null, null, false, false); // no stack trace for perf
            this.abortValue = abortValue;
        }
    }

    /**
     * Captures a reference to the intermediate value at the async point,
     * to be read after the main chain completes.
     */
    private static final class AsyncCapture<C> {
        final FlowDoc<?, ?, ?> doc;
        final AtomicReference<Object> valueRef; // written by the main chain at the async point
        final Flow<Object, ?, C> flow;

        @SuppressWarnings("unchecked")
        <T> AsyncCapture(AtomicReference<Object> valueRef, Flow<T, ?, C> flow) {
            this.doc = flow.getFlowDoc();
            this.valueRef = valueRef;
            this.flow = (Flow<Object, ?, C>) flow;
        }
    }

    // -- Builder ------------------------------------------------------------

    /**
     * The flow builder.  {@code T} is the type of the intermediate value
     * after all steps added so far.  It changes with each type-transforming
     * step, giving compile-time safety.
     *
     * @param <I> original input type (fixed)
     * @param <O> final output type (fixed)
     * @param <C> context type (fixed)
     * @param <T> current intermediate output type (varies)
     */
    public static class Builder<I, O, C, T> {

        private final FlowMaker<I, O, C> flowMaker;
        /** Accumulated computation: (originalInput, context) -&gt; currentIntermediate */
        private final BiFunction<I, C, T> composed;
        /** Docs for each step, in order */
        private final List<FlowDoc<?, ?, ?>> stepDocs;
        /** Captured async steps (fire-and-forget) */
        private final List<AsyncCapture<C>> asyncCaptures;

        private Builder(FlowMaker<I, O, C> flowMaker,
                        BiFunction<I, C, T> composed,
                        List<FlowDoc<?, ?, ?>> stepDocs,
                        List<AsyncCapture<C>> asyncCaptures) {
            this.flowMaker = flowMaker;
            this.composed = composed;
            this.stepDocs = stepDocs;
            this.asyncCaptures = asyncCaptures;
        }

        // -- Error handler registration -------------------------------------

        public Builder<I, O, C, T> onError(int type, KnownErrorHandler<O, C> handler) {
            flowMaker.errorHandlers.putIfAbsent(type, handler);
            return this;
        }

        public Builder<I, O, C, T> onKnownError(int type, KnownErrorHandler<O, C> handler) {
            flowMaker.errorHandlers.putIfAbsent(type, handler);
            return this;
        }

        public Builder<I, O, C, T> onUnknownError(UnknownErrorHandler<O, C> handler) {
            flowMaker.globalErrorHandler = handler;
            return this;
        }

        // -- Type-transforming steps (T -> O1) ------------------------------

        /**
         * Add a pure (side-effect-free) computation.
         */
        public <O1> Builder<I, O, C, O1> pure(IPureFunction<T, O1, C> func) {
            return next(func.getFlowDoc(),
                (input, ctx) -> func.pureCalculate(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a side-effecting computation.
         */
        public <O1> Builder<I, O, C, O1> effect(ISideEffect<T, O1, C> func) {
            return next(func.getFlowDoc(),
                (input, ctx) -> func.processWithSideEffect(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a sub-flow (built via FlowMaker or FlowHelper).
         */
        public <O1> Builder<I, O, C, O1> flow(Flow<T, O1, C> subFlow) {
            requireSubFlow(subFlow, "flow");
            return next(subFlow.getFlowDoc(),
                (input, ctx) -> subFlow.run(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a branch (YesNoBranch or CaseBranch).
         */
        public <O1> Builder<I, O, C, O1> branch(Flow<T, O1, C> branchFlow) {
            requireBranchFlow(branchFlow);
            return next(branchFlow.getFlowDoc(),
                (input, ctx) -> branchFlow.run(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a MapReduce flow.
         */
        public <O1> Builder<I, O, C, O1> mapReduce(MapReduceFlow<T, O1, C, ?, ?, ?> flow) {
            return next(flow.getFlowDoc(),
                (input, ctx) -> flow.run(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a fold-left flow.
         */
        public <O1> Builder<I, O, C, O1> foldl(Flow<T, O1, C> foldlFlow) {
            if (!(foldlFlow instanceof FoldlFlow)) {
                throw new IllegalArgumentException("foldl() requires a FoldlFlow instance");
            }
            return next(foldlFlow.getFlowDoc(),
                (input, ctx) -> foldlFlow.run(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a Map flow (element-wise transformation over a List).
         */
        public <O1> Builder<I, O, C, O1> map(Flow<T, O1, C> mapFlow) {
            if (!(mapFlow instanceof MapFlow)) {
                throw new IllegalArgumentException("map() requires a MapFlow instance");
            }
            return next(mapFlow.getFlowDoc(),
                (input, ctx) -> mapFlow.run(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a loop flow.
         */
        public <O1> Builder<I, O, C, O1> loop(LoopFlow<T, O1, C> loopFlow) {
            return next(loopFlow.getFlowDoc(),
                (input, ctx) -> loopFlow.run(composed.apply(input, ctx), ctx));
        }

        /**
         * Add a CountDown flow (concurrent fan-out).
         */
        public <O1> Builder<I, O, C, O1> countDown(CountDownFlow<T, O1, ?, C> countDownFlow) {
            return next(countDownFlow.getFlowDoc(),
                (input, ctx) -> countDownFlow.run(composed.apply(input, ctx), ctx));
        }

        // -- Pass-through steps (T unchanged) -------------------------------

        /**
         * Add an abort-when checkpoint. If the condition triggers, the entire
         * flow exits early with the abort flow's output.
         */
        public Builder<I, O, C, T> abort(AbortWhenFlow<T, O, C> abortFlow) {
            List<FlowDoc<?, ?, ?>> docs = appendDoc(abortFlow.getFlowDoc());
            return new Builder<>(flowMaker,
                (input, ctx) -> {
                    T mid = composed.apply(input, ctx);
                    Either<T, O> result = abortFlow.run(mid, ctx);
                    if (Either.isRight(result)) {
                        throw new AbortSignal(Either.getRight(result));
                    }
                    return Either.getLeft(result);
                }, docs, asyncCaptures);
        }

        /**
         * Add a conditional throw checkpoint. If the condition is met,
         * throws a {@link FlowError} that may be caught by error handlers.
         */
        public Builder<I, O, C, T> throwWhen(ThrowWhenFlow<T, C> throwFlow) {
            List<FlowDoc<?, ?, ?>> docs = appendDoc(throwFlow.getFlowDoc());
            return new Builder<>(flowMaker,
                (input, ctx) -> {
                    T mid = composed.apply(input, ctx);
                    throwFlow.run(mid, ctx); // throws FlowError if condition met
                    return mid;
                }, docs, asyncCaptures);
        }

        /**
         * Modify the shared context in place (like Haskell's Reader.local).
         */
        public Builder<I, O, C, T> local(ModifyContext<T, C> modifyFlow) {
            List<FlowDoc<?, ?, ?>> docs = appendDoc(modifyFlow.getFlowDoc());
            return new Builder<>(flowMaker,
                (input, ctx) -> {
                    T mid = composed.apply(input, ctx);
                    modifyFlow.modify(mid, ctx);
                    return mid;
                }, docs, asyncCaptures);
        }

        /**
         * Add a trace point for debugging.
         */
        public Builder<I, O, C, T> trace(TraceFlow<T, C> traceFlow) {
            List<FlowDoc<?, ?, ?>> docs = appendDoc(traceFlow.getFlowDoc());
            return new Builder<>(flowMaker,
                (input, ctx) -> {
                    T mid = composed.apply(input, ctx);
                    traceFlow.trace(mid, ctx);
                    return mid;
                }, docs, asyncCaptures);
        }

        /**
         * Add a fire-and-forget async step. The async flow receives the
         * intermediate value at this point in the chain and runs on the
         * configured executor. The main chain continues without waiting.
         * <p>
         * Requires {@link FlowMaker#asyncExecutor(ExecutorService)} to have
         * been called first.
         */
        public Builder<I, O, C, T> async(Flow<T, ?, C> asyncFlow) {
            if (flowMaker.executor == null) {
                throw new IllegalStateException(
                    "asyncExecutor must be configured before using async()");
            }
            requireSubFlow(asyncFlow, "async");
            List<FlowDoc<?, ?, ?>> docs = appendDoc(asyncFlow.getFlowDoc());

            // Capture the intermediate value via a mutable holder that the
            // main chain writes at the async point — avoids re-running the
            // chain (and re-triggering aborts etc.) in build().
            AtomicReference<Object> capturedInput = new AtomicReference<>();
            BiFunction<I, C, T> wrapper = (input, ctx) -> {
                T mid = composed.apply(input, ctx);
                capturedInput.set(mid);
                return mid;
            };

            List<AsyncCapture<C>> newCaptures = new ArrayList<>(asyncCaptures);
            newCaptures.add(new AsyncCapture<>(capturedInput, asyncFlow));
            return new Builder<>(flowMaker, wrapper, docs, newCaptures);
        }

        // -- Build ----------------------------------------------------------

        /**
         * Seal the chain and produce a runnable {@link Flow}.
         */
        @SuppressWarnings("unchecked")
        public Flow<I, O, C> build() {
            // At this point T == O by construction (the last step's output is
            // the final output type), but Java's type system can't see it.
            BiFunction<I, C, O> finalComposed = (BiFunction<I, C, O>) (Object) composed;

            FlowDoc<I, O, C> finalDoc = buildDoc();
            Map<Integer, KnownErrorHandler<O, C>> finalErrorHandlers =
                new HashMap<>(flowMaker.errorHandlers);
            UnknownErrorHandler<O, C> finalGlobalHandler = flowMaker.globalErrorHandler;
            ExecutorService exec = flowMaker.executor;
            List<AsyncCapture<C>> finalCaptures = List.copyOf(asyncCaptures);

            return new SubFlow.ISubFlow<>() {
                @Override
                public FlowDoc<I, O, C> getFlowDoc() {
                    return finalDoc;
                }

                @Override
                public O run(I input, C context) {
                    try {
                        O result = finalComposed.apply(input, context);
                        // Fire async steps after the main chain produces its result
                        for (AsyncCapture<C> capture : finalCaptures) {
                            Object asyncInput = capture.valueRef.get();
                            exec.submit(() -> capture.flow.run(asyncInput, context));
                        }
                        return result;
                    } catch (AbortSignal signal) {
                        return (O) signal.abortValue;
                    } catch (FlowError e) {
                        KnownErrorHandler<O, C> handler = finalErrorHandlers.get(e.getType());
                        if (handler == null) {
                            log.warn("Unhandled FlowError type={} in flow='{}'",
                                e.getType(), finalDoc.desc);
                            throw e;
                        }
                        return handler.handler(e.getContent(), context);
                    } catch (Exception e) {
                        if (finalGlobalHandler == null) {
                            throw e;
                        }
                        return finalGlobalHandler.handler(e, context);
                    }
                }

                @Override
                public String getFlowName() {
                    return "FlowMaker:" + finalDoc.desc;
                }
            };
        }

        // -- Internal helpers -----------------------------------------------

        /**
         * Create the next Builder with a new composed function and accumulated doc.
         */
        private <O1> Builder<I, O, C, O1> next(FlowDoc<?, ?, ?> doc,
                                                BiFunction<I, C, O1> newComposed) {
            return new Builder<>(flowMaker, newComposed, appendDoc(doc), asyncCaptures);
        }

        private List<FlowDoc<?, ?, ?>> appendDoc(FlowDoc<?, ?, ?> doc) {
            List<FlowDoc<?, ?, ?>> docs = new ArrayList<>(stepDocs);
            docs.add(doc);
            return docs;
        }

        private FlowDoc<I, O, C> buildDoc() {
            FlowDoc<I, O, C> doc = new FlowDoc<>(flowMaker.desc, FlowType.SUB_FLOW,
                "FlowMaker");
            for (FlowDoc<?, ?, ?> stepDoc : stepDocs) {
                doc.add(stepDoc);
            }
            return doc;
        }

        // -- Validation -----------------------------------------------------

        private static void requireSubFlow(Flow<?, ?, ?> flow, String label) {
            if (!(flow instanceof SubFlow.ISubFlow)) {
                throw new IllegalArgumentException(
                    label + " must be built via FlowMaker or FlowHelper" +
                    " (SubFlow.ISubFlow required), got: " + flow.getClass().getSimpleName());
            }
        }

        private static void requireBranchFlow(Flow<?, ?, ?> flow) {
            if (!(flow instanceof IYesNoBranchFlow) && !(flow instanceof IMultiBranchFlow)) {
                throw new IllegalArgumentException(
                    "branch() requires a YesNoBranch or CaseBranch instance, got: " +
                    flow.getClass().getSimpleName());
            }
        }
    }
}