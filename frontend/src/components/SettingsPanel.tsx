import { commandRegistry } from '../commands/commandRegistry';
import { useSettingsStore, type Theme } from '../stores/settingsStore';
import { JAVA_SNIPPETS } from '../editor/javaSnippets';

const FONT_SIZES = [12, 13, 14, 16, 18, 20, 24];

const EDITOR_SHORTCUTS: [string, string][] = [
  ['Ctrl+F', 'Find'],
  ['Ctrl+H', 'Find and replace'],
  ['Ctrl+/', 'Toggle line comment'],
  ['Ctrl+D', 'Select next occurrence'],
  ['Alt+Up / Alt+Down', 'Move line up / down'],
  ['Alt+Click', 'Add another cursor'],
  ['Ctrl+Z / Ctrl+Y', 'Undo / Redo'],
  ['F1', 'Command palette'],
];

function ShortcutList({ items }: { items: [string, string][] }) {
  return (
    <dl className="space-y-1">
      {items.map(([keys, label]) => (
        <div key={keys} className="flex gap-3 text-xs">
          <dt className="w-36 flex-none font-mono text-stone-700 dark:text-stone-200">{keys}</dt>
          <dd className="text-stone-500 dark:text-stone-400">{label}</dd>
        </div>
      ))}
    </dl>
  );
}

export function SettingsPanel() {
  const { theme, fontSize, minimap, wordWrap, setTheme, setFontSize, setMinimap, setWordWrap } =
    useSettingsStore();
  const appShortcuts: [string, string][] = commandRegistry
    .list()
    .filter((c) => c.shortcut)
    .map((c) => [c.shortcut as string, c.title]);

  return (
    <div className="space-y-5">
      <label className="block text-xs font-medium text-stone-700 dark:text-stone-200">
        Page theme
        <select
          className="input mt-1"
          value={theme}
          onChange={(e) => setTheme(e.target.value as Theme)}
        >
          <option value="light">Light</option>
          <option value="dark">Dark</option>
        </select>
      </label>

      <label className="block text-xs font-medium text-stone-700 dark:text-stone-200">
        Editor font size
        <select
          className="input mt-1"
          value={fontSize}
          onChange={(e) => setFontSize(Number(e.target.value))}
        >
          {FONT_SIZES.map((size) => (
            <option key={size} value={size}>
              {size}px
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-2 text-xs font-medium text-stone-700 dark:text-stone-200">
        <input
          type="checkbox"
          className="accent-java-500"
          checked={minimap}
          onChange={(e) => setMinimap(e.target.checked)}
        />
        Show minimap
      </label>

      <label className="flex items-center gap-2 text-xs font-medium text-stone-700 dark:text-stone-200">
        <input
          type="checkbox"
          className="accent-java-500"
          checked={wordWrap}
          onChange={(e) => setWordWrap(e.target.checked)}
        />
        Wrap long lines
      </label>

      <section>
        <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-stone-400">Java Jr shortcuts</h3>
        <ShortcutList items={appShortcuts} />
      </section>

      <section>
        <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-stone-400">Editor shortcuts</h3>
        <ShortcutList items={EDITOR_SHORTCUTS} />
      </section>

      <section>
        <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-stone-400">Java snippets</h3>
        <p className="mb-2 text-xs text-stone-500 dark:text-stone-400">
          Type a prefix, then press Tab to expand it. Tab again moves to the next blank.
        </p>
        <ShortcutList items={JAVA_SNIPPETS.map((s) => [s.prefixes.join(' / '), s.title])} />
      </section>

      <p className="text-xs text-stone-500 dark:text-stone-400">
        Browsers reserve some shortcuts (Ctrl+N, Ctrl+T, Ctrl+W), and a few may differ on your system, so those
        cannot be used here.
      </p>
    </div>
  );
}