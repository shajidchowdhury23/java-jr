import type { JdkClass } from './types';

export class ClassCatalog {
  private readonly byName = new Map<string, JdkClass>();

  constructor(classes: JdkClass[]) {
    for (const cls of classes) {
      this.byName.set(cls.name, cls);
    }
  }

  find(name: string): JdkClass | undefined {
    return this.byName.get(name);
  }

  /** Like find, but follows aliases: ArrayList gives the List description. */
  resolve(name: string): JdkClass | undefined {
    const cls = this.byName.get(name);
    return cls?.aliasOf ? this.byName.get(cls.aliasOf) : cls;
  }

  all(): JdkClass[] {
    return [...this.byName.values()];
  }
}