package mage.gateway.session;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Alex Alvarez
 */
public class EventLogTest {

    @Test
    public void numbersEventsFromOneAndReadsAfterAPoint() throws Exception {
        EventLog log = new EventLog(10);
        assertThat(log.lastSeq()).isZero();
        assertThat(log.append("A", "1")).isEqualTo(1);
        assertThat(log.append("B", "2")).isEqualTo(2);
        assertThat(log.append("C", "3")).isEqualTo(3);

        List<EventLog.Event> events = log.after(1);
        assertThat(events).extracting(EventLog.Event::getSeq).containsExactly(2L, 3L);
        assertThat(events).extracting(EventLog.Event::getName).containsExactly("B", "C");
        assertThat(log.after(0)).hasSize(3);
        assertThat(log.after(3)).isEmpty();
        assertThat(log.after(99)).isEmpty();
    }

    @Test
    public void keepsTheNewestEventsAndRefusesReadsFromBeforeThem() throws Exception {
        EventLog log = new EventLog(3);
        for (int i = 1; i <= 5; i++) {
            log.append("E", String.valueOf(i));
        }
        assertThat(log.oldestKept()).isEqualTo(3);
        assertThat(log.after(2)).extracting(EventLog.Event::getData).containsExactly("3", "4", "5");
        assertThatThrownBy(() -> log.after(1)).isInstanceOf(EventsGoneException.class);
        assertThatThrownBy(() -> log.after(0)).isInstanceOf(EventsGoneException.class);
    }

    @Test
    public void awaitReturnsWhenAnEventArrivesOrTheTimeRunsOut() throws Exception {
        EventLog log = new EventLog(10);
        long start = System.currentTimeMillis();
        assertThat(log.await(0, 50)).isEmpty();
        assertThat(System.currentTimeMillis() - start).isGreaterThanOrEqualTo(40);

        CountDownLatch waiting = new CountDownLatch(1);
        AtomicReference<List<EventLog.Event>> received = new AtomicReference<>();
        Thread reader = new Thread(() -> {
            try {
                waiting.countDown();
                received.set(log.await(0, 10000));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        reader.start();
        assertThat(waiting.await(5, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(50);
        log.append("GAME_UPDATE", "{}");
        reader.join(5000);
        assertThat(received.get()).extracting(EventLog.Event::getName).containsExactly("GAME_UPDATE");
    }

    @Test
    public void closingWakesReadersAndIgnoresLaterEvents() throws Exception {
        EventLog log = new EventLog(10);
        Thread closer = new Thread(() -> {
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            log.close();
        });
        closer.start();
        long start = System.currentTimeMillis();
        assertThat(log.await(0, 10000)).isEmpty();
        assertThat(System.currentTimeMillis() - start).isLessThan(5000);
        assertThat(log.isClosed()).isTrue();
        log.append("LATE", "{}");
        assertThat(log.lastSeq()).isZero();
    }
}
