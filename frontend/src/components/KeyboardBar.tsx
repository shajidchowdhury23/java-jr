import { ArrowDown, ArrowLeft, ArrowRight, ArrowUp, type LucideIcon } from 'lucide-react';
import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { getEditor } from '../editor/editorRef';
import { useTouchDevice } from '../hooks/useTouchDevice';

const BAR_HEIGHT = 44;
/** The visual viewport is at least this much shorter than the window while the on-screen keyboard is up. */
const MIN_KEYBOARD_HEIGHT = 120;

interface SymbolKey {
  label: string;
  text: string;
  name: string;
  /** Two marks that go in together, with the cursor between them. */
  pair?: boolean;
}

const SYMBOLS: SymbolKey[] = [
  { label: '{', text: '{', name: 'Left curly bracket' },
  { label: '}', text: '}', name: 'Right curly bracket' },
  { label: '(', text: '(', name: 'Left parenthesis' },
  { label: ')', text: ')', name: 'Right parenthesis' },
  { label: ';', text: ';', name: 'Semicolon' },
  { label: '""', text: '""', name: 'Double quotes', pair: true },
  { label: "+", text: "+", name: 'Plus', pair: true },
  { label: '=', text: '=', name: 'Equals sign' },
];

const ARROWS: { command: string; name: string; Icon: LucideIcon }[] = [
  { command: 'cursorUp', name: 'Move the cursor up', Icon: ArrowUp },
  { command: 'cursorDown', name: 'Move the cursor down', Icon: ArrowDown },
  { command: 'cursorLeft', name: 'Move the cursor left', Icon: ArrowLeft },
  { command: 'cursorRight', name: 'Move the cursor right', Icon: ArrowRight },
];

function typeSymbol(text: string): void {
  const editor = getEditor();
  if (!editor) return;
  editor.focus();
  // Source "keyboard" makes the editor treat this like real typing: brackets close themselves and
  // typing ) in front of a ) steps over it.
  editor.trigger('keyboard', 'type', { text });
}

function insertPair(pair: string): void {
  const editor = getEditor();
  const model = editor?.getModel();
  const selection = editor?.getSelection();
  if (!editor || !model || !selection) return;
  editor.focus();
  const selected = model.getValueInRange(selection);
  editor.executeEdits('keyboard-bar', [
    { range: selection, text: pair[0] + selected + pair[1], forceMoveMarkers: true },
  ]);
  // Nothing selected: leave the cursor between the two marks. Something selected: it is now wrapped.
  if (selection.isEmpty()) editor.trigger('keyboard-bar', 'cursorLeft', null);
}

function moveCursor(command: string): void {
  const editor = getEditor();
  if (!editor) return;
  editor.focus();
  editor.trigger('keyboard-bar', command, null);
}

interface Placement {
  visible: boolean;
  /** Distance from the top of the screen, so the bar sits just above the on-screen keyboard. */
  top: number;
}

/** Tracks whether the editor is being typed in with an on-screen keyboard, and where that keyboard starts. */
function useKeyboardBarPlacement(enabled: boolean): Placement {
  const [placement, setPlacement] = useState<Placement>({ visible: false, top: 0 });

  useEffect(() => {
    if (!enabled) {
      setPlacement((was) => (was.visible ? { visible: false, top: 0 } : was));
      return;
    }
    const viewport = window.visualViewport;

    const update = () => {
      const active = document.activeElement;
      const inEditor = active !== null && active.closest('.monaco-editor') !== null;
      const keyboardHeight = viewport ? window.innerHeight - viewport.height - viewport.offsetTop : 0;
      const visible = inEditor && keyboardHeight > MIN_KEYBOARD_HEIGHT;
      const top = viewport ? Math.round(viewport.offsetTop + viewport.height - BAR_HEIGHT) : 0;
      setPlacement((was) => (was.visible === visible && was.top === top ? was : { visible, top }));
    };
    // After a focus change the new element is only active a moment later.
    const afterFocusChange = () => window.setTimeout(update, 0);

    update();
    document.addEventListener('focusin', afterFocusChange);
    document.addEventListener('focusout', afterFocusChange);
    window.addEventListener('scroll', update, { passive: true });
    viewport?.addEventListener('resize', update);
    viewport?.addEventListener('scroll', update);
    return () => {
      document.removeEventListener('focusin', afterFocusChange);
      document.removeEventListener('focusout', afterFocusChange);
      window.removeEventListener('scroll', update);
      viewport?.removeEventListener('resize', update);
      viewport?.removeEventListener('scroll', update);
    };
  }, [enabled]);

  return placement;
}

const KEY_CLASS =
  'flex h-9 min-w-0 flex-1 items-center justify-center rounded-md bg-stone-700 font-mono text-base text-stone-100 active:bg-stone-500';

/**
 * A row of code keys that appears just above the on-screen keyboard while the editor is being typed in
 * on a phone or tablet: brackets, semicolon, quotes, equals sign, and four cursor arrows.
 */
export function KeyboardBar() {
  const touchDevice = useTouchDevice();
  const { visible, top } = useKeyboardBarPlacement(touchDevice);
  if (!touchDevice || !visible) return null;

  // Pressing a key must not take the focus away from the editor, or the keyboard would close.
  const keepFocus = (event: { preventDefault: () => void }) => event.preventDefault();

  return createPortal(
    <div
      role="toolbar"
      aria-label="Code keys"
      className="fixed inset-x-0 z-50 flex items-center gap-1 border-t border-stone-700 bg-stone-900 px-1.5"
      style={{ top, height: BAR_HEIGHT }}
    >
      {SYMBOLS.map((key) => (
        <button
          key={key.label}
          type="button"
          className={KEY_CLASS}
          aria-label={key.name}
          onPointerDown={keepFocus}
          onMouseDown={keepFocus}
          onClick={() => (key.pair ? insertPair(key.text) : typeSymbol(key.text))}
        >
          {key.label}
        </button>
      ))}
      <span className="mx-0.5 h-5 w-px flex-none bg-stone-600" aria-hidden="true" />
      {ARROWS.map(({ command, name, Icon }) => (
        <button
          key={command}
          type="button"
          className={KEY_CLASS}
          aria-label={name}
          onPointerDown={keepFocus}
          onMouseDown={keepFocus}
          onClick={() => moveCursor(command)}
        >
          <Icon className="h-4 w-4" aria-hidden="true" />
        </button>
      ))}
    </div>,
    document.body,
  );
}