package com.javajr.sandbox;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * The keyboard of a running program: text the user sends is written to the program's standard input.
 * Text sent before the program is ready is kept and delivered as soon as it is. The total amount of
 * input is limited, so a caller cannot make the backend buffer or write without end.
 */
public final class ProgramInput {

    public enum Result {
        ACCEPTED,
        CLOSED,
        LIMIT_EXCEEDED
    }

    private final long maxBytes;
    private final StringBuilder pending = new StringBuilder();
    private OutputStream stream;
    private boolean endRequested;
    private boolean closed;
    private long accepted;

    public ProgramInput(long maxBytes) {
        this.maxBytes = maxBytes;
    }

    /** Called once the program's standard input exists: sends anything typed so far. */
    public synchronized void attach(OutputStream stream) {
        if (closed) {
            closeQuietly(stream);
            return;
        }
        this.stream = stream;
        if (pending.length() > 0) {
            writeNow(pending.toString());
            pending.setLength(0);
        }
        if (endRequested) {
            closeStream();
        }
    }

    public synchronized Result write(String text) {
        if (closed || endRequested) {
            return Result.CLOSED;
        }
        long bytes = text.getBytes(StandardCharsets.UTF_8).length;
        if (accepted + bytes > maxBytes) {
            return Result.LIMIT_EXCEEDED;
        }
        accepted += bytes;
        if (stream == null) {
            pending.append(text);
        } else {
            writeNow(text);
        }
        return Result.ACCEPTED;
    }

    /** No more input: the program sees the end of its input, like pressing Ctrl+D in a console. */
    public synchronized void end() {
        if (closed || endRequested) {
            return;
        }
        endRequested = true;
        if (stream != null) {
            closeStream();
        }
    }

    /** The program has ended: nothing more can be sent. */
    public synchronized void close() {
        pending.setLength(0);
        closeStream();
        closed = true;
    }

    private void writeNow(String text) {
        try {
            stream.write(text.getBytes(StandardCharsets.UTF_8));
            stream.flush();
        } catch (IOException e) {
            // The program has already ended; further input is pointless.
            closed = true;
        }
    }

    private void closeStream() {
        if (stream != null) {
            closeQuietly(stream);
            stream = null;
        }
        closed = true;
    }

    private static void closeQuietly(OutputStream stream) {
        try {
            stream.close();
        } catch (IOException ignored) {
            // Nothing useful to do.
        }
    }
}