# API contract (v1)

| Method | Path | Purpose |
|--------|------|---------|
| POST | /api/v1/execute | Start a run, returns executionId |
| POST | /api/v1/compile | Compile only |
| POST | /api/v1/diagnostics | Compiler + static analysis |
| POST | /api/v1/format | Format source |
| POST | /api/v1/stop/{executionId} | Cancel a run |
| GET | /api/v1/executions/{id} | Result summary |
| GET | /api/v1/executions/{id}/output | Captured output |
| GET | /api/v1/health | Liveness |
| GET | /api/v1/metrics | Metrics |
| WS | /ws/executions/{id} | Live output and status |

## Error model
{ "timestamp": "...", "status": 429, "code": "RATE_LIMITED",
  "message": "Too many runs. Try again shortly.", "requestId": "..." }

## Result example
{ "executionId": "abc123", "status": "COMPLETED", "stdout": "Hello\n",
  "stderr": "", "exitCode": 0, "executionTimeMs": 420 }

Execute requests include an optional `stdin` field (unused in v1)
so input support can be added without breaking the contract.