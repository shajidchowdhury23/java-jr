# Extensions and language support

## Java Jr extensions (not VS Code extensions)

Desktop VS Code extensions are programs that run in Node.js with full access to the machine.
They cannot run inside a web page, so Java Jr does **not** claim to support them.

Java Jr has its own small extension model. An extension is plain data plus commands:

| Contribution       | Status      | Example                                        |
|--------------------|-------------|------------------------------------------------|
| `snippets`         | implemented | `sout`, `fori`, `main`                         |
| `commands`         | implemented | "Snippets: Show Java Snippets"                 |
| `completionClasses`| implemented | String, List, Map, Math (library suggestions)  |
| themes, UI panels  | planned     | theme packs, learning tools                    |

Built-in features use the same registry (`frontend/src/extensions/`), so a future extension
needs no special treatment.

## Library suggestions: how they work

There is no Java language server in the browser. Instead:

1. The text before the dot is read to find the expression, e.g. `names.stream().filter(...)`.
2. The type of the first name is found by reading its declaration in the file
   (locals, parameters, for-each variables, `var x = new ...`).
3. Each step of the chain looks up the return type in a built-in table of common JDK classes,
   substituting generics (a `List<String>` returns `String` from `get`).
4. The methods of the final type are offered. Choosing a class name adds a missing import.

### Limits

- Only the JDK classes in the table are known. Your own classes get no suggestions.
- Variables assigned from method calls (`var x = compute();`) cannot be resolved.
- No parameter hints, no go-to-definition, no rename.

### Adding real IntelliSense later

The Eclipse JDT language server gives full IntelliSense but needs hundreds of MB of memory and
several seconds of startup per user session, plus a workspace per user. That is too heavy for
a lightweight playground. The suggestion provider is registered behind the extension registry,
so a language-server-backed provider can replace or extend it without changing the editor.