package com.ibotix.utils;

import org.testng.IAnnotationTransformer;
import org.testng.annotations.ITestAnnotation;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/** Registers {@link RetryOnInfraError} on every test. */
public class RetryTransformer implements IAnnotationTransformer {
    // TestNG calls this for every @Test, so the retry rule is applied globally without editing each test.
    @Override
    public void transform(ITestAnnotation annotation, Class testClass, Constructor testConstructor, Method testMethod) {
        annotation.setRetryAnalyzer(RetryOnInfraError.class);
    }
}
