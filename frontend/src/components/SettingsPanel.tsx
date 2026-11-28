import { commandRegistry } from '../commands/commandRegistry';
import { extensionRegistry } from '../extensions/registry';
import { useSettingsStore, type Theme } from '../stores/settingsStore';

const FONT_SIZES = [12, 13, 14, 16, 18, 20, 24];

const EDITOR_SHORTCUTS: [string, string][] = [
  ['Ctrl+F', 'Find'],
  ['Ctrl+H', 'Find and replace'],
  ['Ctrl+/', 'Toggle line comment'],
  ['Ctrl+D', 'Select next occurrence'],
  ['Alt+Up / Alt+Down', 'Move line up / down'],
  ['Alt+Click', 'Add another cursor'],
  ['Ctrl+Z / Ctrl+Y', 'Undo / Redo'],
  ['F8 / Shift+F8', 'Next / previous problem'],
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
  const { theme, fontSize, wordWrap, setTheme, setFontSize, setWordWrap, autoImports, setAutoImports } = useSettingsStore();
  const appShortcuts: [string, string][] = commandRegistry
    .list()
    .filter((c) => c.shortcut)
    .map((c) => [c.shortcut as string, c.title]);
  const snippets = extensionRegistry.snippets();
  const extensions = extensionRegistry.list();

  return (
    <div className="space-y-5">
      <label className="block text-xs font-medium text-stone-700 dark:text-stone-200">
        Page theme
        <select className="input mt-1" value={theme} onChange={(e) => setTheme(e.target.value as Theme)}>
          <option value="light">Light</option>
          <option value="dark">Dark</option>
        </select>
      </label>

      <label className="block text-xs font-medium text-stone-700 dark:text-stone-200">
        Editor font size
        <select className="input mt-1" value={fontSize} onChange={(e) => setFontSize(Number(e.target.value))}>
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
          checked={wordWrap}
          onChange={(e) => setWordWrap(e.target.checked)}
        />
        Wrap long lines
      </label>


      <label className="flex items-center gap-2 text-xs font-medium text-stone-700 dark:text-stone-200">
        <input
          type="checkbox"
          className="accent-java-500"
          checked={autoImports}
          onChange={(e) => setAutoImports(e.target.checked)}
        />
        Add imports automatically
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
        <ShortcutList items={snippets.map((s) => [s.prefixes.join(' / '), s.title])} />
      </section>

      <section>
        <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-stone-400">Extensions</h3>
        <ul className="space-y-2">
          {extensions.map((extension) => (
            <li key={extension.id} className="text-xs">
              <span className="font-semibold text-stone-700 dark:text-stone-200">{extension.name}</span>
              <p className="text-stone-500 dark:text-stone-400">{extension.description}</p>
            </li>
          ))}
        </ul>
        <p className="mt-2 text-xs text-stone-500 dark:text-stone-400">
          These are Java Jr extensions. Desktop VS Code extensions cannot run inside a web browser.
        </p>
      </section>

      <p className="text-xs text-stone-500 dark:text-stone-400">
        Browsers reserve some shortcuts (Ctrl+N, Ctrl+T, Ctrl+W), and a few may differ on your system, so those
        cannot be used here.
      </p>
    </div>
  );
}