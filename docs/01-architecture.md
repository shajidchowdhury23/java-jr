# Architecture

## Layers (backend)
Controller -> Application service -> Domain logic -> Infrastructure

## Interfaces
- JavaCompilerService
- JavaExecutionService
- SandboxService (DockerSandboxService now; gVisor/Firecracker later)
- FormatterService (google-java-format)
- DiagnosticsService (javac diagnostics + static analysis)
- HistoryRepository (frontend: LocalHistoryRepository now; CloudHistoryRepository later)

## Execution lifecycle
IDLE -> QUEUED -> COMPILING -> COMPILED -> RUNNING -> COMPLETED
Failure states: COMPILATION_ERROR, RUNTIME_ERROR, TIMEOUT, MEMORY_LIMIT,
CPU_LIMIT, CANCELLED, SANDBOX_ERROR, SYSTEM_ERROR

Every run ends in exactly one terminal state. Terminal states cannot transition.

## Run flow
1. Validate request (size, class name, charset).
2. Create temp workspace; write Main.java.
3. Start container (no network, read-only root, CPU/mem/pids limits).
4. javac, then java; arguments passed as arrays, never shell strings.
5. Stream stdout/stderr over WebSocket.
6. Collect exit code and timing.
7. Remove container and workspace (always, in a finally block).

## REST vs WebSocket
- REST: compile, format, diagnostics, health, execution lookup.
- WebSocket: live output, status updates, stop events. Output is a stream,
  so polling would add latency and load.
- Stop is also exposed as REST (`POST /stop/{id}`) so it works if the socket drops.

## Frontend modules
editor/ terminal/ diagnostics/ history/ commands/ services/ stores/
- Command registry: command id -> handler; shortcuts map to command ids.
- Extension abstraction: Java Jr extensions contribute commands, snippets,
  themes. These are NOT desktop VS Code extensions.

## History
IndexedDB, keyed by generated UUID (never by source code). The UI states
"Saved in this browser only". No keystroke-level writes; saves are explicit
plus a debounced autosave draft.

## Data model (only when server persistence is introduced)
execution_records(id, status, duration_ms, exit_code, source_size, created_at)
Indexed on created_at and status. No source code stored by default.

## Java version
Configured in one place (`JAVA_VERSION`, default 21), used by the sandbox image build.