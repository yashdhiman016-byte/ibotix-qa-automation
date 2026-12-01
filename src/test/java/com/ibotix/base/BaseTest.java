package com.ibotix.base;

import com.ibotix.utils.Config;
import com.ibotix.utils.Steps;
import io.qameta.allure.Allure;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.time.Duration;

/**
 * Parent of every test class. Gives each test its own browser (created before, closed after),
 * plus small helpers (open a page, wait for visibility, run JavaScript, rename a test in the report).
 * Keeping this in one place means test classes contain only test logic, no setup/teardown.
 */
public abstract class BaseTest {

    // NOTE: TestNG shares ONE instance of a test class between parallel threads, so the driver and the
    // wait must never be instance fields. They live in thread-locals and are read through these accessors.
    private static final ThreadLocal<WebDriverWait> WAIT = new ThreadLocal<>();

    // Returns the browser that belongs to the CURRENT thread (see DriverFactory).
    protected WebDriver driver() {
        return DriverFactory.get();
    }

    // Explicit wait (20s) for the current thread; explicit waits are used instead of Thread.sleep to avoid flakiness.
    protected WebDriverWait waiter() {
        return WAIT.get();
    }

    // Runs before EVERY test method: fresh browser per test = tests are isolated and can run in parallel.
    @BeforeMethod(alwaysRun = true)
    public void setUp() {
        WebDriver d = DriverFactory.start();
        WAIT.set(new WebDriverWait(d, Duration.ofSeconds(20)));
    }

    // Runs after EVERY test (even on failure): attach evidence to Allure, then always close the browser.
    @AfterMethod(alwaysRun = true)
    public void tearDown(ITestResult result) {
        try {
            // final screenshot for every test, pass or fail
            String status = result.isSuccess() ? "PASSED" : "FAILED";
            Steps.screenshot("Final screenshot (" + status + ")");
            if (!result.isSuccess() && result.getThrowable() != null) {
                Allure.addAttachment("Failure reason", result.getThrowable().toString());
            }
        } finally {
            // remove thread-locals so a reused worker thread never sees a stale driver/wait
            WAIT.remove();
            DriverFactory.quit();
        }
    }

    // ---- helpers ----

    /** Sets a readable name for the current test in the Allure report (use in data-driven tests). */
    protected void title(String format, Object... args) {
        String name = String.format(format, args);
        Allure.getLifecycle().updateTestCase(tc -> tc.setName(name));
    }

    // Opens BASE_URL + path and waits until the page is usable.
    protected void open(String path) {
        driver().get(Config.BASE_URL + path);
        // EAGER load strategy returns early; wait for "complete" (page hydrated, click handlers attached),
        // but never fail a test only because a slow third-party script keeps the page from finishing.
        try {
            new org.openqa.selenium.support.ui.WebDriverWait(driver(), Duration.ofSeconds(20))
                    .until(d -> "complete".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
        } catch (org.openqa.selenium.TimeoutException ignored) {
            waiter().until(d -> !"loading".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
        }
    }

    // True if the element becomes visible within the wait time, false otherwise (never throws).
    protected boolean visible(By by) {
        try {
            waiter().until(ExpectedConditions.visibilityOfElementLocated(by));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // Runs JavaScript in the page; used when a normal Selenium click/type is blocked (e.g. covered by the chat widget).
    protected Object js(String script, Object... args) {
        return ((JavascriptExecutor) driver()).executeScript(script, args);
    }
}
