package com.ibotix.utils;

import org.openqa.selenium.WebDriverException;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

/** Re-runs a test once when it failed because of the browser/network (timeouts), never for assertion failures. */
public class RetryOnInfraError implements IRetryAnalyzer {
    private int attempts = 0; // one retry maximum, so real bugs are never hidden by repeated runs

    @Override
    public boolean retry(ITestResult result) {
        Throwable t = result.getThrowable();
        // retry only browser/network problems (WebDriverException), not assertion failures or missing elements
        boolean infra = t instanceof WebDriverException && !(t instanceof org.openqa.selenium.NoSuchElementException)
                || (t != null && t.getMessage() != null && t.getMessage().contains("Timed out receiving message from renderer"));
        if (infra && attempts < 1) {
            attempts++;
            return true;
        }
        return false;
    }
}
