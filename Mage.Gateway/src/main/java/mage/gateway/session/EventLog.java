package mage.gateway.session;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One session's recent events, numbered by the gateway. XMage's messageId can restart when a client reconnects, so
 * streams resume by the gateway's own sequence number; the messageId stays in each event's data.
 * <p>
 * The log keeps the last N events. A reader asking for events that were already dropped gets
 * {@link EventsGoneException} and must re-read the state it needs. Appending never blocks on readers.
 *
 * @author Alex Alvarez
 */
public final class EventLog {

    /**
     * One event: its sequence number, its name (an XMage callback method or a gateway notice) and its JSON data
     */
    public static final class Event {

        private final long seq;
        private final String name;
        private final String data;

        Event(long seq, String name, String data) {
            this.seq = seq;
            this.name = name;
            this.data = data;
        }

        public long getSeq() {
            return seq;
        }

        public String getName() {
            return name;
        }

        public String getData() {
            return data;
        }
    }

    private final Event[] ring;
    private long nextSeq = 1;
    private boolean closed;

    public EventLog(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Event log capacity must be positive");
        }
        this.ring = new Event[capacity];
    }

    public synchronized long append(String name, String data) {
        if (closed) {
            return lastSeq();
        }
        long seq = nextSeq++;
        ring[(int) (seq % ring.length)] = new Event(seq, name, data);
        notifyAll();
        return seq;
    }

    /**
     * Sequence number of the newest event, or 0 before the first
     */
    public synchronized long lastSeq() {
        return nextSeq - 1;
    }

    private long firstKept() {
        return Math.max(1, nextSeq - ring.length);
    }

    /**
     * Sequence number of the oldest event still kept (1 before the log wraps)
     */
    public synchronized long oldestKept() {
        return firstKept();
    }

    /**
     * Events after {@code seq}, oldest first
     *
     * @throws EventsGoneException if some of them were already dropped
     */
    public synchronized List<Event> after(long seq) throws EventsGoneException {
        if (seq < 0) {
            throw new IllegalArgumentException("Event sequence numbers start at 0");
        }
        if (seq + 1 < firstKept()) {
            throw new EventsGoneException(seq, firstKept());
        }
        if (seq >= lastSeq()) {
            return Collections.emptyList();
        }
        List<Event> events = new ArrayList<>((int) (lastSeq() - seq));
        for (long next = seq + 1; next < nextSeq; next++) {
            events.add(ring[(int) (next % ring.length)]);
        }
        return events;
    }

    /**
     * Waits up to {@code timeoutMillis} for events after {@code seq}; returns them, or none on timeout or close
     */
    public synchronized List<Event> await(long seq, long timeoutMillis) throws EventsGoneException, InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (!closed && seq >= lastSeq()) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) {
                break;
            }
            wait(left);
        }
        return after(seq);
    }

    /**
     * Ends the log: waiting readers return, later events are ignored
     */
    public synchronized void close() {
        closed = true;
        notifyAll();
    }

    public synchronized boolean isClosed() {
        return closed;
    }
}
