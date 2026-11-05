package industries.angelic.behavioral.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a {@code public static void name(TestContext t)} method as an in-world test. Register its class with
 * {@link GameTests#register}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GameTest {

    /** Ticks before the test fails. */
    int timeout() default 400;

    /** One line shown when listing tests. */
    String description() default "";
}
