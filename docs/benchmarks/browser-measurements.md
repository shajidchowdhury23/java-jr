# Browser measurements

Measured on 2026-10-24. Production build served by `npm run preview`, in a private window (empty cache,
no extensions), Chrome 155 on Windows 11, AMD Ryzen 5 5600G, 7.3 GB memory. The page was served from
the same computer, so there is almost no network time in these numbers.

## Page load

| Part | Gzipped |
|---|---:|
| Page shell (app code and styles, usable before the editor arrives) | 78.9 KB |
| Editor (Monaco core, its worker, Java support and styles) | 937.3 KB |
| **Total** | **1,016 KB** (3,909 KB before compression) |

| Event | Time |
|---|---:|
| First contentful paint | 308 ms |
| DOM content loaded | 209 ms |
| Last file finished downloading | 575 ms |

| File | Raw KB | Gzip KB |
|---|---:|---:|
| EditorPane (Monaco core) | 3278.8 | 845.5 |
| index (app code) | 238.0 | 73.3 |
| editor.worker | 226.3 | 69.7 |
| EditorPane (styles) | 130.3 | 20.6 |
| index (styles) | 32.0 | 5.6 |
| java (language support) | 3.4 | 1.5 |

Notes: gzip sizes were estimated in the browser and can differ by a few percent from a server's.
Timings are indicative only (no real network). For a first visit, 1,016 KB is about 0.8 seconds at
10 Mbps by simple arithmetic (not a measurement). Serving compressed files with long-lived caching
(Part F) means returning visitors download almost nothing.

## History operations (browser storage)

Each saved program is about 6.5 KB (code plus 3 older versions). Search reads everything, filters in
memory and sorts, as the app does. Measured with the raw IndexedDB API, not through the app's own code,
and without drawing the list on screen.

| Operation | Samples | Mean ms | p50 ms | p95 ms | Max ms |
|---|---:|---:|---:|---:|---:|
| Save one program (filling to 1,000) | 1000 | 0.21 | 0.2 | 0.3 | 0.8 |
| List all, 100 programs | 30 | 3.32 | 2.5 | 6.5 | 6.5 |
| Search, rare word, 100 programs | 30 | 3.22 | 2.6 | 8.9 | 9.0 |
| Search, matches everything, 100 programs | 30 | 3.56 | 2.7 | 10.5 | 11.6 |
| List all, 1000 programs | 30 | 49.39 | 47.9 | 59.5 | 61.3 |
| Search, rare word, 1000 programs | 30 | 49.62 | 49.2 | 58.4 | 64.3 |
| Search, matches everything, 1000 programs | 30 | 50.70 | 50.2 | 57.8 | 58.0 |
| Delete one program (from 1,000) | 100 | 0.19 | 0.2 | 0.3 | 0.6 |