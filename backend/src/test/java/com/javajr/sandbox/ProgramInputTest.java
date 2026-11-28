package com.javajr.sandbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;

class ProgramInputTest {

    private static final class Recorder extends ByteArrayOutputStream {
        boolean closed;

        @Override
        public void close() {
            closed = true;
        }
    }

    @Test
    void holdsTextTypedBeforeTheProgramIsReadyAndDeliversItOnAttach() {
        ProgramInput input = new ProgramInput(100);
        assertEquals(ProgramInput.Result.ACCEPTED, input.write("Ada\n"));

        Recorder stream = new Recorder();
        input.attach(stream);

        assertEquals("Ada\n", stream.toString());
    }

    @Test
    void writesStraightThroughOnceAttached() {
        ProgramInput input = new ProgramInput(100);
        Recorder stream = new Recorder();
        input.attach(stream);

        input.write("one\n");
        input.write("two\n");

        assertEquals("one\ntwo\n", stream.toString());
    }

    @Test
    void refusesInputBeyondTheLimit() {
        ProgramInput input = new ProgramInput(5);

        assertEquals(ProgramInput.Result.ACCEPTED, input.write("abc"));
        assertEquals(ProgramInput.Result.LIMIT_EXCEEDED, input.write("def"));
    }

    @Test
    void countsBytesNotCharacters() {
        ProgramInput input = new ProgramInput(3);

        assertEquals(ProgramInput.Result.LIMIT_EXCEEDED, input.write("\u00e9\u00e9"));
    }

    @Test
    void endClosesTheStreamAndRefusesFurtherInput() {
        ProgramInput input = new ProgramInput(100);
        Recorder stream = new Recorder();
        input.attach(stream);

        input.end();

        assertTrue(stream.closed);
        assertEquals(ProgramInput.Result.CLOSED, input.write("x"));
    }

    @Test
    void endRequestedBeforeAttachStillDeliversWhatWasTyped() {
        ProgramInput input = new ProgramInput(100);
        input.write("a\n");
        input.end();

        Recorder stream = new Recorder();
        input.attach(stream);

        assertEquals("a\n", stream.toString());
        assertTrue(stream.closed);
    }

    @Test
    void closeIsSafeToRepeatAndRefusesWrites() {
        ProgramInput input = new ProgramInput(100);
        Recorder stream = new Recorder();
        input.attach(stream);

        input.close();
        input.close();

        assertTrue(stream.closed);
        assertEquals(ProgramInput.Result.CLOSED, input.write("x"));
    }

    @Test
    void attachingAfterCloseClosesTheStreamAtOnce() {
        ProgramInput input = new ProgramInput(100);
        input.close();

        Recorder stream = new Recorder();
        input.attach(stream);

        assertTrue(stream.closed);
    }
}