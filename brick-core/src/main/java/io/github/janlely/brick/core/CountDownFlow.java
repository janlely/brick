package io.github.janlely.brick.core;

import lombok.SneakyThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collector;

/**
 * A concurrent fan-out flow: runs multiple sub-flows in parallel using a
 * {@link CountDownLatch} and collects their results.
 *
 * @param <I>  the input type
 * @param <O>  the collected output type
 * @param <O1> the output type of each individual sub-flow
 * @param <C>  the context type
 */
public class CountDownFlow<I, O, O1, C> implements Flow<I, O, C> {

    private final String desc;
    private final int count;
    private final List<Flow<I, O1, C>> flows;
    private final Collector<O1, ?, O> collector;
    private final ExecutorService executorService;
    private final long timeout;

    /**
     * @param desc            human-readable description
     * @param timeout         max wait time in milliseconds
     * @param executorService the executor to run sub-flows on
     * @param count           expected number of sub-flows
     * @param collector       result collector
     * @param flows           the sub-flows to run in parallel
     */
    @SafeVarargs
    public CountDownFlow(String desc,
                         long timeout,
                         ExecutorService executorService,
                         int count,
                         Collector<O1, ?, O> collector,
                         Flow<I, O1, C>... flows) {
        if (count == 0) {
            throw new IllegalArgumentException("count must be > 0");
        }
        this.desc = desc;
        this.timeout = timeout;
        this.executorService = executorService;
        this.count = count;
        this.collector = collector;
        this.flows = new ArrayList<>();
        for (Flow<I, O1, C> flow : flows) {
            if (!(flow instanceof SubFlow.ISubFlow)) {
                throw new IllegalArgumentException(
                    "Each flow in CountDownFlow must be built via FlowMaker or FlowHelper, got: " +
                    flow.getClass().getSimpleName());
            }
            this.flows.add(flow);
        }
        if (this.flows.size() != count) {
            throw new IllegalArgumentException(
                "count=" + count + " but " + this.flows.size() + " flows provided");
        }
    }

    @Override
    public FlowDoc<I, O, C> getFlowDoc() {
        FlowDoc<I, O, C> flowDoc = new FlowDoc<>(desc, FlowType.COUNT_DOWN, getFlowName());
        for (Flow<I, O1, C> flow : flows) {
            flowDoc.innerFlowDocs.add(flow.getFlowDoc());
        }
        return flowDoc;
    }

    @Override
    public String getFlowName() {
        return CountDownFlow.class.getSimpleName();
    }

    @SneakyThrows
    @Override
    public O run(I input, C context) {
        CountDownLatch latch = new CountDownLatch(count);
        List<O1> results = Collections.synchronizedList(new ArrayList<>());
        for (Flow<I, O1, C> flow : flows) {
            executorService.submit(() -> {
                results.add(flow.run(input, context));
                latch.countDown();
            });
        }
        latch.await(timeout, TimeUnit.MILLISECONDS);
        return results.stream().collect(collector);
    }
}