import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { endProgramInput, sendProgramInput } from '../execution/runner';
import { useExecutionStore } from '../stores/executionStore';

/** The keyboard of a running program: Enter sends a line, "End input" (or Ctrl+D) ends the input. */
export function TerminalInput() {
  const status = useExecutionStore((s) => s.status);
  const readsInput = useExecutionStore((s) => s.readsInput);
  const [text, setText] = useState('');
  const inputRef = useRef<HTMLInputElement>(null);
  const running = status === 'RUNNING';

  // A program that reads input is about to ask for it: put the cursor in the box.
  useEffect(() => {
    if (running && readsInput) inputRef.current?.focus();
  }, [running, readsInput]);

  useEffect(() => {
    if (!running) setText('');
  }, [running]);

  function submit(event: FormEvent) {
    event.preventDefault();
    if (!running) return;
    const line = text;
    setText('');
    void sendProgramInput(`${line}\n`);
  }

  function onKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (running && event.ctrlKey && event.key.toLowerCase() === 'd') {
      event.preventDefault();
      void endProgramInput();
    }
  }

  return (
    <form
      onSubmit={submit}
      className="flex items-center gap-2 border-t border-stone-800 bg-stone-900 px-3 py-2 font-mono text-sm"
    >
      <span className="text-stone-500" aria-hidden="true">
        ›
      </span>
      <input
        ref={inputRef}
        value={text}
        onChange={(event) => setText(event.target.value)}
        onKeyDown={onKeyDown}
        disabled={!running}
        maxLength={4000}
        autoComplete="off"
        spellCheck={false}
        aria-label="Program input"
        placeholder={running ? 'Type input for the program, then press Enter' : 'Input is available while a program runs'}
        className="min-w-0 flex-1 rounded border border-stone-700 bg-stone-950 px-2 py-1 text-stone-100 placeholder:text-stone-500 focus:outline-none focus:ring-2 focus:ring-java-500/40 disabled:opacity-50"
      />
      <button
        type="submit"
        disabled={!running}
        className="rounded border border-stone-700 px-2 py-1 text-stone-300 transition-colors hover:bg-stone-800 disabled:cursor-not-allowed disabled:opacity-40"
      >
        Send
      </button>
      <button
        type="button"
        disabled={!running}
        onClick={() => void endProgramInput()}
        title="Tell the program there is no more input (Ctrl+D)"
        className="rounded border border-stone-700 px-2 py-1 text-stone-300 transition-colors hover:bg-stone-800 disabled:cursor-not-allowed disabled:opacity-40"
      >
        End input
      </button>
    </form>
  );
}