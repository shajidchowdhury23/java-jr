import { extensionRegistry } from '../extensions/registry';
import { ClassCatalog } from './catalog';

let cached: { version: number; catalog: ClassCatalog } | null = null;

/** The classes the editor knows about, rebuilt only when an extension is added or removed. */
export function currentCatalog(): ClassCatalog {
  if (!cached || cached.version !== extensionRegistry.version) {
    cached = { version: extensionRegistry.version, catalog: new ClassCatalog(extensionRegistry.completionClasses()) };
  }
  return cached.catalog;
}