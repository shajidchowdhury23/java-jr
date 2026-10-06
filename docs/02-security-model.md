# Security model

Treat all submitted code as hostile. The container is the security
boundary, not input validation.

| Threat | Control |
|--------|---------|
| Infinite loop | Wall-clock timeout, then kill the container |
| Fork bomb | `--pids-limit` |
| Memory exhaustion | `--memory` with swap disabled |
| CPU hogging | `--cpus` |
| Network access | `--network none` |
| Filesystem abuse | read-only root, tmpfs workspace, non-root user, all capabilities dropped |
| Privilege escalation | `--security-opt no-new-privileges` |
| Huge output | Output cap; kill on exceed |
| Oversized source | Request size limit (default 64 KB) |
| Path traversal | Fixed filename; class name validated against a strict regex |
| Command injection | No shell; argument arrays only |
| Abuse | Per-IP rate limit, concurrency cap, queue cap, HTTP 429 |
| Env inspection | Clean environment inside the container |

## Known limits
Docker shares the host kernel. For stronger isolation on a public
deployment, run containers under gVisor (runsc) or Firecracker.
The `SandboxService` interface allows this swap without API changes.