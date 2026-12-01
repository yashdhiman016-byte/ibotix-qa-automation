package com.ibotix.utils;

import com.ibotix.base.DriverFactory;
import io.qameta.allure.Allure;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

import java.io.ByteArrayInputStream;

/** Allure step helpers: every step gets a screenshot attached to the report. */
public final class Steps {
    private Steps() {}

    // Takes a PNG of the current page and attaches it to the Allure report.
    public static void screenshot(String name) {
        WebDriver d = DriverFactory.get();
        if (d == null) return;
        try {
            byte[] png = ((TakesScreenshot) d).getScreenshotAs(OutputType.BYTES);
            Allure.addAttachment(name, "image/png", new ByteArrayInputStream(png), "png");
        } catch (Exception ignored) {
            // page may be closing / alert open; never fail a test because of a screenshot
        }
    }

    /** Runs an action as an Allure step, then attaches a screenshot of the page. */
    public static void step(String name, Runnable action) {
        Allure.step(name, () -> {
            try {
                action.run();
            } finally {
                screenshot("After: " + name);
            }
        });
    }
}
