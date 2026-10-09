package com.javajr.sandbox;

import java.time.Duration;
import java.util.List;

/** One isolated environment for one execution. */
public interface Sandbox extends AutoCloseable {

    void writeFile(String fileName, String content);

    ExecResult exec(List<String> command, OutputSink sink, Duration timeout);

    boolean wasOomKilled();

    /** Forcefully terminates everything inside and removes the sandbox. Safe to call repeatedly. */
    void kill();

    @Override
    void close();
}