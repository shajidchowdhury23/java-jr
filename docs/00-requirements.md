# Requirements

## Functional
| ID | Requirement |
|----|-------------|
| F1 | Monaco editor with Java highlighting, autocomplete, folding, minimap, find/replace, multi-cursor, themes |
| F2 | Run: compile and execute in a sandbox; show stdout, stderr, exit code, time |
| F3 | Stop: terminate the running program, including infinite loops |
| F4 | Debug: classify results as ERROR, WARNING, POTENTIAL_ISSUE, INFO |
| F5 | Beautify: format with a real Java formatter |
| F6 | Download: save as `<PublicClass>.java`, default `Main.java` |
| F7 | History: save, open, rename, delete (with confirmation), duplicate, search, sort, restore |
| F8 | Anonymous use: no login, no Google dependency |
| F9 | VS Code-style shortcuts through a command registry |
| F10 | Beginner-friendly error explanations, with the raw stack trace expandable |

## Non-functional
| ID | Requirement |
|----|-------------|
| N1 | Untrusted code never runs in the Spring Boot process |
| N2 | Every run has CPU, memory, process, time, output and network limits |
| N3 | Per-IP rate limit and concurrency cap, returning HTTP 429 |
| N4 | All limits are configurable through environment variables |
| N5 | Structured logs; never log full source code |
| N6 | Keyboard accessible; errors not signalled by colour alone |
| N7 | Responsive: desktop, tablet, mobile |
| N8 | Only measured numbers appear in the README or resume |

## Out of scope for the first release
Accounts, cloud sync, multi-file projects, Maven/Gradle, stdin UI,
collaboration, AI assistant. The interfaces leave room for each.