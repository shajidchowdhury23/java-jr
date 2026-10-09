package com.javajr.sandbox;

import java.time.Duration;
import java.util.List;

/** Runs a short-lived command (argument array, never a shell string) and captures its output. */
public interface CommandRunner {

    /** stdin may be null. */
    CommandResult run(List<String> command, Duration timeout, byte[] stdin);
}