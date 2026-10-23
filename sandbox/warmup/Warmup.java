import java.util.*;
import java.util.function.*;
import java.util.stream.*;

public class Warmup {

    enum Color { RED, GREEN, BLUE }

    record Point(int x, int y) {
        double distance() {
            return Math.sqrt(x * x + y * y);
        }
    }

    sealed interface Shape permits Circle, Square { }

    record Circle(double radius) implements Shape { }

    record Square(double side) implements Shape { }

    interface Greeter {
        String greet(String name);
    }

    static abstract class Animal {
        protected final String name;

        Animal(String name) {
            this.name = name;
        }

        abstract String sound();

        @Override
        public String toString() {
            return name + " says " + sound();
        }
    }

    static class Dog extends Animal {
        Dog(String name) {
            super(name);
        }

        String sound() {
            return "woof";
        }
    }

    static <T extends Comparable<T>> T largest(List<T> items) {
        T best = items.get(0);
        for (T item : items) {
            if (item.compareTo(best) > 0) {
                best = item;
            }
        }
        return best;
    }

    static double area(Shape shape) {
        return switch (shape) {
            case Circle c -> Math.PI * c.radius() * c.radius();
            case Square s -> s.side() * s.side();
        };
    }

    public static void main(String[] args) throws Exception {
        var names = new ArrayList<String>(List.of("Ada", "Bob", "Cy"));
        Map<String, Integer> lengths = new HashMap<>();
        for (String name : names) {
            lengths.merge(name, name.length(), Integer::sum);
        }
        List<Integer> squares = IntStream.rangeClosed(1, 5).boxed().map(n -> n * n).collect(Collectors.toList());
        String joined = names.stream().filter(n -> n.length() > 2).map(String::toUpperCase)
                .collect(Collectors.joining(", "));
        Optional<String> first = names.stream().findFirst();
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            builder.append(i).append(',');
        }
        String text = """
                Hello
                """;
        Greeter greeter = name -> "Hi " + name;
        Supplier<Point> supplier = () -> new Point(3, 4);
        int[] numbers = {3, 1, 2};
        Arrays.sort(numbers);
        try {
            Object value = Integer.parseInt("12");
            if (value instanceof Integer number && number > 10) {
                System.out.println(number);
            }
        } catch (NumberFormatException e) {
            System.out.println(e.getMessage());
        } finally {
            System.out.println("done");
        }
        Color color = Color.GREEN;
        switch (color) {
            case RED:
                break;
            default:
                break;
        }
        System.out.println(names + " " + lengths + squares + joined + first + builder + text
                + greeter.greet("x") + supplier.get().distance() + Arrays.toString(numbers)
                + largest(names) + new Dog("Rex") + area(new Circle(1)));
        Thread thread = new Thread(() -> System.out.println("thread"));
        thread.start();
        thread.join();
    }
}