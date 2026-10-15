import { JDK_CLASSES } from '../completion/jdkData';
import { JAVA_SNIPPETS } from '../editor/javaSnippets';
import { useUiStore } from '../stores/uiStore';
import { extensionRegistry } from './registry';

let registered = false;

/** The features that ship with Java Jr, delivered through the same registry future extensions will use. */
export function registerBuiltInExtensions(): void {
  if (registered) return;
  registered = true;

  extensionRegistry.register({
    id: 'java-jr.snippets',
    name: 'Java snippets',
    description: 'Type a prefix such as sout, fori or main, then press Tab.',
    contributes: {
      snippets: JAVA_SNIPPETS,
      commands: [
        {
          id: 'snippets.browse',
          title: 'Snippets: Show Java Snippets',
          run: () => useUiStore.getState().openDrawer('settings'),
        },
      ],
    },
  });

  extensionRegistry.register({
    id: 'java-jr.library-suggestions',
    name: 'Java library suggestions',
    description: 'Suggests methods of common Java classes (String, List, Map, Math, ...) and adds missing imports.',
    contributes: { completionClasses: JDK_CLASSES },
  });
}