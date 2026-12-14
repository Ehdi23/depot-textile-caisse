package com.depottextile.caisse.scanner;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.RepeatedTest;

class RecentRequestsTest {

    private static final int THREADS = 8;
    private static final int IDS = 80;

    private final RecentRequests recent = new RecentRequests();
    private final AtomicInteger news = new AtomicInteger();
    private final CountDownLatch together = new CountDownLatch(1);

    @RepeatedTest(50)
    void anIdSeenByManyThreadsAtTheSameInstantIsNewForOneOfThemOnly() throws Exception {
        List<Thread> threads = IntStream.range(0, THREADS).mapToObj(number -> new Thread(this::seeEveryId))
                .collect(Collectors.toList());
        threads.forEach(Thread::start);
        together.countDown();
        for (Thread thread : threads) {
            thread.join();
        }

        assertThat(news).hasValue(IDS);
    }

    private void seeEveryId() {
        try {
            together.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        IntStream.range(0, IDS).filter(id -> recent.isNew("id-" + id)).forEach(id -> news.incrementAndGet());
    }
}
