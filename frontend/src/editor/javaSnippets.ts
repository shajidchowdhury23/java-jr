export interface JavaSnippet {
  /** Typing any of these prefixes offers the snippet. */
  prefixes: string[];
  title: string;
  /** Lines of the snippet. $1, $2 are tab stops; ${1:name} are placeholders; $0 is the final cursor. */
  body: string[];
}

export const JAVA_SNIPPETS: JavaSnippet[] = [
  { prefixes: ['sout', 'sysout'], title: 'System.out.println', body: ['System.out.println($1);'] },
  { prefixes: ['soutv'], title: 'Print a variable with its name', body: ['System.out.println("${1:var} = " + ${1:var});'] },
  { prefixes: ['serr', 'syserr'], title: 'System.err.println', body: ['System.err.println($1);'] },
  { prefixes: ['main', 'psvm'], title: 'main method', body: ['public static void main(String[] args) {', '\t$0', '}'] },
  {
    prefixes: ['fori'],
    title: 'for loop over an index',
    body: ['for (int ${1:i} = 0; ${1:i} < ${2:length}; ${1:i}++) {', '\t$0', '}'],
  },
  {
    prefixes: ['foreach'],
    title: 'for-each loop',
    body: ['for (${1:Type} ${2:item} : ${3:collection}) {', '\t$0', '}'],
  },
  { prefixes: ['while'], title: 'while loop', body: ['while (${1:condition}) {', '\t$0', '}'] },
  { prefixes: ['dowhile'], title: 'do-while loop', body: ['do {', '\t$0', '} while (${1:condition});'] },
  { prefixes: ['if'], title: 'if statement', body: ['if (${1:condition}) {', '\t$0', '}'] },
  {
    prefixes: ['ifelse'],
    title: 'if-else statement',
    body: ['if (${1:condition}) {', '\t$2', '} else {', '\t$0', '}'],
  },
  {
    prefixes: ['switch'],
    title: 'switch statement',
    body: ['switch (${1:expression}) {', '\tcase ${2:value}:', '\t\t$0', '\t\tbreak;', '\tdefault:', '\t\tbreak;', '}'],
  },
  {
    prefixes: ['try', 'trycatch'],
    title: 'try-catch',
    body: ['try {', '\t$1', '} catch (${2:Exception} ${3:e}) {', '\t${4:e.printStackTrace();}', '}'],
  },
  {
    prefixes: ['tryres'],
    title: 'try-with-resources',
    body: ['try (${1:Type} ${2:resource} = ${3:expression}) {', '\t$0', '} catch (${4:Exception} ${5:e}) {', '\t${6:e.printStackTrace();}', '}'],
  },
  { prefixes: ['class'], title: 'class', body: ['public class ${1:Name} {', '\t$0', '}'] },
  { prefixes: ['interface'], title: 'interface', body: ['public interface ${1:Name} {', '\t$0', '}'] },
  { prefixes: ['enum'], title: 'enum', body: ['public enum ${1:Name} {', '\t$0', '}'] },
  { prefixes: ['record'], title: 'record', body: ['public record ${1:Name}(${2:int value}) {', '}'] },
  { prefixes: ['ctor'], title: 'constructor', body: ['public ${1:ClassName}(${2}) {', '\t$0', '}'] },
  {
    prefixes: ['tostring'],
    title: 'toString method',
    body: ['@Override', 'public String toString() {', '\treturn $0;', '}'],
  },
  { prefixes: ['scanner'], title: 'Scanner on System.in', body: ['Scanner ${1:scanner} = new Scanner(System.in);'] },
  { prefixes: ['list'], title: 'ArrayList', body: ['List<${1:String}> ${2:list} = new ArrayList<>();'] },
  {
    prefixes: ['map'],
    title: 'HashMap',
    body: ['Map<${1:String}, ${2:Integer}> ${3:map} = new HashMap<>();'],
  },
  {
    prefixes: ['stream'],
    title: 'stream filter / map / collect',
    body: [
      '${1:list}.stream()',
      '\t.filter(${2:x} -> ${3:condition})',
      '\t.map(${2:x} -> ${4:expression})',
      '\t.collect(Collectors.toList());',
    ],
  },
];