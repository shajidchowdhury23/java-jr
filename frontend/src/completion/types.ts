/** A method of a library class. params is the text inside the parentheses, e.g. "int index". */
export interface JdkMember {
  name: string;
  params: string;
  returns: string;
  doc: string;
}

export interface JdkField {
  name: string;
  type: string;
  doc: string;
}

export interface JdkClass {
  name: string;
  pkg: string;
  kind: 'class' | 'interface';
  doc?: string;
  /** Names of the generic type parameters, e.g. ['E'] for List or ['K', 'V'] for Map. */
  typeParams?: string[];
  methods?: JdkMember[];
  statics?: JdkMember[];
  fields?: JdkField[];
  staticFields?: JdkField[];
  /** This class offers the members of another one (ArrayList behaves like List). */
  aliasOf?: string;
  /** Used internally (arrays, map entries); never offered as a class name. */
  hidden?: boolean;
}