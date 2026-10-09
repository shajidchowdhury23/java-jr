package com.javajr.sandbox;

/** Receives output chunks. Called from several threads. Return false to stop the process (e.g. limit hit). */
@FunctionalInterface
public interface OutputSink {
    boolean accept(StreamType stream, String text);
}