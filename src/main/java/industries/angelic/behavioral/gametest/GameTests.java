package industries.angelic.behavioral.gametest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** All registered game tests, named {@code <group>.<method>}. */
public final class GameTests {

    private static final Map<String, Definition> TESTS = new LinkedHashMap<>();

    private GameTests() {}

    /**
     * Registers every {@link GameTest} method of {@code holder}. The group is the class name without a trailing
     * "GameTests", lower case: {@code TestCowGameTests.fleesFromPlayers} becomes {@code testcow.fleesFromPlayers}.
     */
    public static void register(Class<?> holder) {
        String group = holder.getSimpleName()
            .replaceFirst("GameTests$", "")
            .toLowerCase(Locale.ROOT);
        Method[] methods = holder.getDeclaredMethods();
        // The JVM returns methods in no particular order; sort so runs are repeatable.
        java.util.Arrays.sort(methods, java.util.Comparator.comparing(Method::getName));
        for (Method method : methods) {
            GameTest annotation = method.getAnnotation(GameTest.class);
            if (annotation == null) {
                continue;
            }
            if (!Modifier.isStatic(method.getModifiers()) || method.getParameterTypes().length != 1
                || method.getParameterTypes()[0] != TestContext.class) {
                throw new IllegalArgumentException(
                    holder.getName() + "." + method.getName() + " must be static and take one TestContext");
            }
            method.setAccessible(true);
            String name = group + "." + method.getName();
            if (TESTS.put(name, new Definition(name, annotation, method)) != null) {
                throw new IllegalArgumentException("Two game tests are named " + name);
            }
        }
    }

    public static List<Definition> all() {
        return Collections.unmodifiableList(new ArrayList<>(TESTS.values()));
    }

    /** "all", an exact name, or a prefix such as a group name. */
    public static List<Definition> matching(String pattern) {
        List<Definition> matches = new ArrayList<>();
        for (Definition definition : TESTS.values()) {
            for (String part : pattern.split(",")) {
                if (part.equals("all") || definition.name.startsWith(part)) {
                    matches.add(definition);
                    break;
                }
            }
        }
        return matches;
    }

    public static final class Definition {

        public final String name;
        public final int timeout;
        public final String description;
        private final Method method;

        private Definition(String name, GameTest annotation, Method method) {
            this.name = name;
            this.timeout = annotation.timeout();
            this.description = annotation.description();
            this.method = method;
        }

        void setUp(TestContext context) throws Throwable {
            try {
                method.invoke(null, context);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }
}
