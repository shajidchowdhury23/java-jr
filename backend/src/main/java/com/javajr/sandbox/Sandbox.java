package com.javajr.sandbox;

import java.time.Duration;
import java.util.List;

/** One isolated environment for one execution. */
public interface Sandbox extends AutoCloseable {

    ExecResult exec(List<String> command, OutputSink sink, Duration timeout);

    /** Like exec, but sends stdin to the command and then closes it. */
    ExecResult exec(List<String> command, String stdin, OutputSink sink, Duration timeout);

    /** Like exec, but keeps the command's standard input open: whatever is sent to input reaches the program. */
    ExecResult exec(List<String> command, ProgramInput input, OutputSink sink, Duration timeout);

    boolean wasOomKilled();

    /** Forcefully terminates everything inside and removes the sandbox. Safe to call repeatedly. */
    void kill();

    @Override
    void close();
}