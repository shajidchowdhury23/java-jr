import { historyService } from '../history/historyInstance';
import { api, ApiRequestError, buildWebSocketUrl, type ExecutionResult } from '../services/apiClient';
import { useDiagnosticsStore } from '../stores/diagnosticsStore';
import { useEditorStore } from '../stores/editorStore';
import { selectIsActive, useExecutionStore, type RunKind } from '../stores/executionStore';
import { useTerminalStore, type LineKind } from '../stores/terminalStore';
import { useUiStore } from '../stores/uiStore';
import { messageOf } from '../utils/format';
import { isTerminalStatus, type ExecutionEvent, type ExecutionStatus } from './types';
import { readsStandardInput } from './inputDetection';

const MAX_RECONNECTS = 3;

interface ActiveRun {
  id: string;
  docId: string | null;
  mode: RunKind;
  /** The code that was submitted (results describe exactly this text). */
  code: string;
  lastSeq: number;
  attempts: number;
  finished: boolean;
  /** True once the final server result has been applied (instant findings must not overwrite it). */
  resultApplied: boolean;
  socket: WebSocket | null;
}

const TEXT_KIND: Record<string, LineKind> = {
  STDOUT: 'stdout',
  STDERR: 'stderr',
  STDIN: 'stdout',
  COMPILE_OUTPUT: 'compile-error',
  SYSTEM: 'system',
};

let current: ActiveRun | null = null;

const terminal = () => useTerminalStore.getState();
const execution = () => useExecutionStore.getState();
const diagnostics = () => useDiagnosticsStore.getState();
const ui = () => useUiStore.getState();

export function runProgram(): Promise<void> {
  return start('run');
}

/** Debug = compile with all warnings + static analysis + run, collecting every problem found. */
export function debugProgram(): Promise<void> {
  return start('debug');
}

async function start(mode: RunKind): Promise<void> {
  if (selectIsActive(execution())) return;

  // Add the imports the program needs first, so a forgotten import never blocks the run.
  try {
    const { applyMissingImports } = await import('../editor/autoImports');
    applyMissingImports();
  } catch {
    // The editor may not be loaded yet; the run simply goes ahead.
  }

  const { code, docId } = useEditorStore.getState();
  if (code.trim() === '') {
    ui().flash('Nothing to run: the editor is empty.');
    return;
  }

  const readsInput = readsStandardInput(code);
  terminal().clear();
  diagnostics().clear();
  execution().begin(mode, readsInput);
  ui().setPanelTab('terminal');
  if (readsInput) {
    terminal().append('system', 'This program reads input. Type it in the box under the terminal and press Enter.');
  }

  try {
    const accepted = mode === 'debug' ? await api.debug(code) : await api.execute(code);
    execution().setExecutionId(accepted.executionId);
    const run: ActiveRun = {
      id: accepted.executionId,
      docId,
      mode,
      code,
      lastSeq: 0,
      attempts: 0,
      finished: false,
      resultApplied: false,
      socket: null,
    };
    current = run;
    connect(run);
    if (mode === 'debug') void showInstantFindings(run);
  } catch (error) {
    execution().reset();
    terminal().append('stderr', describeSubmitError(error));
  }
}

export async function stopProgram(): Promise<void> {
  const run = current;
  if (!run || run.finished) return;
  try {
    // REST rather than the socket: it works even if the socket just dropped.
    await api.stop(run.id);
  } catch (error) {
    ui().flash(`Could not stop the program: ${messageOf(error)}`);
  }
}


/** Sends one typed line (with its newline) to the running program. */
export async function sendProgramInput(text: string): Promise<void> {
  const run = current;
  if (!run || run.finished) return;
  try {
    await api.sendInput(run.id, text, false);
  } catch (error) {
    ui().flash(`Could not send the input: ${messageOf(error)}`);
  }
}

/** Tells the running program there is no more input (like Ctrl+D in a console). */
export async function endProgramInput(): Promise<void> {
  const run = current;
  if (!run || run.finished) return;
  try {
    await api.sendInput(run.id, '', true);
  } catch (error) {
    ui().flash(`Could not end the input: ${messageOf(error)}`);
  }
}


function describeSubmitError(error: unknown): string {
  if (error instanceof ApiRequestError) return error.message;
  return 'Cannot reach the Java Jr backend. Is it running?';
}

/** The static analysis answers in milliseconds, long before compile and run are done. */
async function showInstantFindings(run: ActiveRun): Promise<void> {
  try {
    const result = await api.diagnostics(run.code);
    if (run.resultApplied || execution().executionId !== run.id) return;
    diagnostics().setResult({
      diagnostics: result.diagnostics,
      runtimeError: null,
      analyzedCode: run.code,
      origin: 'debug',
      executionId: run.id,
    });
  } catch {
    // The full result will follow once the run finishes.
  }
}

function connect(run: ActiveRun): void {
  const socket = new WebSocket(buildWebSocketUrl(`/ws/executions/${run.id}?after=${run.lastSeq}`));
  run.socket = socket;

  socket.onmessage = (message) => {
    run.attempts = 0;
    let event: ExecutionEvent;
    try {
      event = JSON.parse(message.data as string) as ExecutionEvent;
    } catch {
      return;
    }
    handleEvent(run, event);
  };

  socket.onclose = () => {
    if (run.socket === socket) run.socket = null;
    if (!run.finished && current === run) scheduleReconnect(run);
  };
}

/** Start-up lines the person has no use for: "Starting sandbox...", "$ javac ...", "$ java ...". */
const HIDDEN_START_LINES = /^(Starting sandbox|\$ java)/;

function handleEvent(run: ActiveRun, event: ExecutionEvent): void {
  if (event.seq <= run.lastSeq) return; // already shown (replay after a reconnect)
  run.lastSeq = event.seq;

  if (event.type === 'STATUS' && event.status) {
    applyStatus(run, event.status);
    return;
  }
  if (event.type === 'SYSTEM' && HIDDEN_START_LINES.test(event.text ?? '')) return;
  if (event.text) {
    terminal().appendChunk(TEXT_KIND[event.type] ?? 'stdout', event.text);
  }
}

function applyStatus(run: ActiveRun, status: ExecutionStatus): void {
  execution().setStatus(status);
  if (status === 'RUNNING') execution().markRunStarted();
  if (isTerminalStatus(status)) finish(run, status);
}

function finish(run: ActiveRun, status: ExecutionStatus): void {
  run.finished = true;
  if (current === run) current = null;
  run.socket?.close();
  void loadFinalResult(run);
  void rememberStatus(run, status);
}

async function loadFinalResult(run: ActiveRun): Promise<void> {
  try {
    const result = await api.getExecution(run.id);
    if (execution().executionId !== run.id) return; // a newer run has started

    execution().setFinalTime(run.id, result.runTimeMs > 0 ? result.runTimeMs : result.compileTimeMs);
    run.resultApplied = true;
    diagnostics().setResult({
      diagnostics: result.diagnostics ?? [],
      runtimeError: result.runtimeError ?? null,
      analyzedCode: run.code,
      origin: run.mode,
      executionId: run.id,
    });
    announceProblems(run, result);
  } catch {
    // The footer simply keeps showing "--" and the Diagnostics tab stays as it was.
  }
}

function announceProblems(run: ActiveRun, result: ExecutionResult): void {
  const hasErrors =
    result.runtimeError != null || (result.diagnostics ?? []).some((d) => d.severity === 'ERROR');
  if (hasErrors) {
    terminal().append('system', 'Open the Diagnostics tab for an explanation.');
  }
  if (run.mode === 'debug') {
    ui().setPanelTab('diagnostics');
  }
}

async function rememberStatus(run: ActiveRun, status: ExecutionStatus): Promise<void> {
  if (!run.docId) return;
  try {
    await historyService.setExecutionStatus(run.docId, status);
    ui().bumpHistory();
  } catch {
    // History is a convenience; a failure here must not disturb the run.
  }
}

function scheduleReconnect(run: ActiveRun): void {
  if (run.attempts >= MAX_RECONNECTS) {
    giveUp(run);
    return;
  }
  const delay = 500 * 2 ** run.attempts;
  run.attempts += 1;
  setTimeout(() => {
    if (current === run && !run.finished) connect(run);
  }, delay);
}

function giveUp(run: ActiveRun): void {
  run.finished = true;
  if (current === run) current = null;
  terminal().append('system', 'Lost connection to the server while the program was running.');
  void api.stop(run.id).catch(() => undefined);
  execution().setStatus('SYSTEM_ERROR');
}