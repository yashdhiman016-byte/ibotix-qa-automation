package com.ibotix.utils;

import org.testng.ISuite;
import org.testng.ISuiteListener;

import java.nio.file.Files;
import java.nio.file.Path;

/** Writes environment.properties + categories.json so the Allure report shows run info and groups failures. */
public class AllureSupport implements ISuiteListener {

    // Runs once when the whole suite is finished, before the report is generated.
    @Override
    public void onFinish(ISuite suite) {
        try {
            Path dir = Path.of(System.getProperty("allure.results.directory", "target/allure-results"));
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("environment.properties"),
                    "Site=" + Config.BASE_URL + "\n"
                            + "Browser=Chrome (" + (Config.HEADLESS ? "headless" : "headed") + ")\n"
                            + "OS=" + System.getProperty("os.name") + "\n"
                            + "Java=" + System.getProperty("java.version") + "\n"
                            + "Selenium=4.25.0\n"
                            + "Real form submissions=" + (Config.ALLOW_SUBMIT ? "ENABLED" : "disabled (skipped)") + "\n");
            // categories.json groups failures: real website defects vs. test/environment problems vs. skipped
            Files.writeString(dir.resolve("categories.json"), """
                    [
                      {"name": "Website defects (assertion failed)", "matchedStatuses": ["failed"],
                       "messageRegex": ".*(expected|Expected|Missing|missing|console error|Broken|Unreachable|without alt|not visible|overflow).*"},
                      {"name": "Test / environment problems (timeouts, locators)", "matchedStatuses": ["broken", "failed"],
                       "messageRegex": ".*(Timeout|timeout|NoSuchElement|ElementClickIntercepted|StaleElement|Timed out).*"},
                      {"name": "Skipped (needs -DallowSubmit=true)", "matchedStatuses": ["skipped"]}
                    ]
                    """);
        } catch (Exception ignored) {
        }
    }
}
