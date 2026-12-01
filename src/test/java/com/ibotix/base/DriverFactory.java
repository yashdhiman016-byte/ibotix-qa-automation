package com.ibotix.base;

import com.ibotix.utils.Config;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;

import java.time.Duration;
import java.util.logging.Level;

/**
 * Creates and stores one Chrome browser per thread.
 * ThreadLocal is what makes parallel execution safe: every TestNG worker thread sees only its own driver.
 */
public final class DriverFactory {
    private DriverFactory() {}

    private static final ThreadLocal<WebDriver> DRIVER = new ThreadLocal<>();

    // The current thread's browser (null if none started)
    public static WebDriver get() {
        return DRIVER.get();
    }

    // Builds Chrome with the options below and registers it for this thread.
    public static WebDriver start() {
        ChromeOptions options = new ChromeOptions();
        options.setPageLoadStrategy(org.openqa.selenium.PageLoadStrategy.EAGER); // do not wait for chat widget / trackers
        options.addArguments("--window-size=1440,900", "--disable-notifications", "--remote-allow-origins=*");
        // headless = no visible window; required on CI servers (-Dheadless=true)
        if (Config.HEADLESS) {
            options.addArguments("--headless=new");
        }
        // capture browser console output so tests can assert there are no JavaScript errors
        LoggingPreferences logs = new LoggingPreferences();
        logs.enable(LogType.BROWSER, Level.ALL);
        options.setCapability("goog:loggingPrefs", logs);

        WebDriver driver = new ChromeDriver(options); // Selenium Manager fetches chromedriver
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
        DRIVER.set(driver);
        return driver;
    }

    // Closes the browser and clears the thread-local to avoid leaks between tests.
    public static void quit() {
        WebDriver d = DRIVER.get();
        if (d != null) {
            d.quit();
            DRIVER.remove();
        }
    }
}
