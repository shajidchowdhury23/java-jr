import { DEFAULT_SOURCE } from './defaultSource';

export interface Preset {
  id: string;
  label: string;
  code: string;
}

export const PRESETS: Preset[] = [
  { id: 'hello', label: 'Hello World', code: DEFAULT_SOURCE },
  {
    id: 'streams',
    label: 'Streams',
    code: `import java.util.List;
import java.util.stream.Collectors;

public class Main {
    public static void main(String[] args) {
        List<Integer> numbers = List.of(12, 45, 68, 23, 89, 34, 90);

        List<Integer> evenSquares = numbers.stream()
            .filter(n -> n % 2 == 0)
            .map(n -> n * n)
            .sorted()
            .collect(Collectors.toList());

        System.out.println("Original: " + numbers);
        System.out.println("Even squares: " + evenSquares);
    }
}
`,
  },
  {
    id: 'exceptions',
    label: 'Exceptions',
    code: `public class Main {
    public static void main(String[] args) {
        int a = 10;
        int b = 0;

        System.out.println("About to divide...");
        System.out.println(a / b);
    }
}
`,
  },
  {
    id: 'threads',
    label: 'Virtual Threads',
    code: `import java.util.concurrent.Executors;

public class Main {
    public static void main(String[] args) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= 3; i++) {
                int id = i;
                executor.submit(() ->
                    System.out.println("Virtual task #" + id + " on " + Thread.currentThread()));
            }
        }
        System.out.println("All virtual tasks finished!");
    }
}
`,
  },
];

/** True when the code is one of the built-in examples (nothing of the user's would be lost). */
export function isBuiltInSource(code: string): boolean {
  return PRESETS.some((preset) => preset.code === code);
}