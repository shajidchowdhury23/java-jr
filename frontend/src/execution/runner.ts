import { historyService } from '../history/historyInstance';
import { api, ApiRequestError, buildWebSocketUrl } from '../services/apiClient';
import { useEditorStore } from '../stores/editorStore';
import { selectIsActive, useExecutionStore } from '../stores/executionStore';
import { useTerminalStore, type LineKind } from '../stores/terminalStore';
import { useUiStore } from '../stores/uiStore';
import { messageOf } from '../utils/format';
import { isTerminalStatus, type ExecutionEvent, type ExecutionStatus } from './types';

const MAX_RECONNECTS = 3;

interface ActiveRun {
  id: string;
  docId: string | null;
  lastSeq: number;
  attempts: number;
  finished: boolean;
  socket: WebSocket | null;
}

const TEXT_KIND: Record<string, LineKind> = {
  STDOUT: 'stdout',
  STDERR: 'stderr',
  COMPILE_OUTPUT: 'compile-error',
  SYSTEM: 'system',
};

let current: ActiveRun | null = null;

const terminal = () => useTerminalStore.getState();
const execution = () => useExecutionStore.getState();
const ui = () => useUiStore.getState();

export async function runProgram(): Promise<void> {
  if (selectIsActive(execution())) return;

  const { code, docId } = useEditorStore.getState();
  if (code.trim() === '') {
    ui().flash('Nothing to run: the editor is empty.');
    return;
  }

  terminal().clear();
  execution().reset();
  execution().setStatus('QUEUED');
  ui().setPanelTab('terminal');

  try {
    const accepted = await api.execute(code);
    execution().setExecutionId(accepted.executionId);
    const run: ActiveRun = {
      id: accepted.executionId,
      docId,
      lastSeq: 0,
      attempts: 0,
      finished: false,
      socket: null,
    };
    current = run;
    connect(run);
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

function describeSubmitError(error: unknown): string {
  if (error instanceof ApiRequestError) return error.message;
  return 'Cannot reach the Java Jr backend. Is it running?';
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

function handleEvent(run: ActiveRun, event: ExecutionEvent): void {
  if (event.seq <= run.lastSeq) return; // already shown (replay after a reconnect)
  run.lastSeq = event.seq;

  if (event.type === 'STATUS' && event.status) {
    applyStatus(run, event.status);
    return;
  }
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
  void loadFinalTime(run);
  void rememberStatus(run, status);
}

async function loadFinalTime(run: ActiveRun): Promise<void> {
  try {
    const result = await api.getExecution(run.id);
    execution().setFinalTime(run.id, result.runTimeMs > 0 ? result.runTimeMs : result.compileTimeMs);
  } catch {
    // The footer simply keeps showing "--".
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