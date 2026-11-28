package io.github.tsiw.bulkmine.test.harness;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a test for {@link TestRunner}. The method takes one
 * {@link TestContext} and passes by returning.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface BulkTest {
	/** Part of the tree survey, which only runs when asked for. */
	boolean survey() default false;
}
