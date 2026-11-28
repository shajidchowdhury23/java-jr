package com.javajr.execution;

public enum EventType {
    STATUS,
    STDOUT,
    STDERR,
    /** Input the user typed for the program (shown in the terminal in order, like a console). */
    STDIN,
    COMPILE_OUTPUT,
    SYSTEM
}