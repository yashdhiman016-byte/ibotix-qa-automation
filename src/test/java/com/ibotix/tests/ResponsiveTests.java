package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Steps;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.Dimension;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertTrue;

/**
 * Responsive layout checks across common device sizes (mobile, tablet, laptop, desktop).
 * Window size is set per test; driver() is a ThreadLocal accessor so resizing one browser does
 * not affect tests running in parallel.
 */
@Epic("IBOTIX.AI website")
@Feature("Responsive layout")
public class ResponsiveTests extends BaseTest {

    // Viewport sizes in pixels: {label, width, height}. They represent typical phone, tablet,
    // laptop and full-HD desktop screens.
    private static final Object[][] VIEWPORTS = {
            {"Mobile 375x812", 375, 812},
            {"Tablet 768x1024", 768, 1024},
            {"Laptop 1366x768", 1366, 768},
            {"Desktop 1920x1080", 1920, 1080}};

    // Representative pages covering each section of the site (home, company, product, use case, solution).
    private static final String[] PAGES = {
            "/", "/company/contact-us", "/company/pricing", "/product/the-doc-forensics",
            "/use-case/banking", "/solution/intelligent-automation", "/company/about-us"};

    // Builds the full matrix: every viewport combined with every page (rows of label, width, height, path).
    @DataProvider(name = "viewportsAndPages")
    public Object[][] data() {
        List<Object[]> rows = new ArrayList<>();
        for (Object[] vp : VIEWPORTS) {
            for (String page : PAGES) rows.add(new Object[]{vp[0], vp[1], vp[2], page});
        }
        return rows.toArray(new Object[0][]);
    }

    // Checks that content fits the screen width. Sideways scrolling signals broken responsive layout.
    // Expected: document scrollWidth does not exceed clientWidth.
    @Test(dataProvider = "viewportsAndPages", description = "No horizontal scrolling at this viewport")
    @Severity(SeverityLevel.NORMAL)
    public void noHorizontalOverflow(String name, int w, int h, String path) {
        title("No sideways scrolling on %s at %s", path, name);
        Steps.step("Resize browser to " + name, () -> driver().manage().window().setSize(new Dimension(w, h)));
        Steps.step("Open " + path, () -> open(path));
        Steps.step("Verify no horizontal overflow", () -> {
            long scrollW = ((Number) js("return document.documentElement.scrollWidth")).longValue();
            long clientW = ((Number) js("return document.documentElement.clientWidth")).longValue();
            // +1 tolerates sub-pixel rounding differences between the two measurements
            assertTrue(scrollW <= clientW + 1, "Horizontal overflow on " + path + " at " + name
                    + " (scrollWidth=" + scrollW + ", clientWidth=" + clientW + ")");
        });
    }

    // Checks mobile navigation. Without a menu button phone users cannot reach other pages.
    // Expected: at 375x812 a visible menu button exists in the header.
    @Test(description = "Mobile: header shows a menu (hamburger) button instead of the full nav")
    @Severity(SeverityLevel.CRITICAL)
    public void mobileMenuWorks() {
        // 375x812 matches a typical phone-sized screen, below the desktop breakpoint
        Steps.step("Resize to mobile", () -> driver().manage().window().setSize(new Dimension(375, 812)));
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Verify a menu button is visible in the header", () -> {
            // "Visible" means rendered (offsetParent not null) and non-zero width, which excludes hidden desktop buttons
            Object visible = js("return [...document.querySelectorAll('header button, banner button, button[aria-label*=\"menu\" i]')]"
                    + ".some(b => b.offsetParent !== null && b.getBoundingClientRect().width > 0)");
            assertTrue(Boolean.TRUE.equals(visible), "No visible menu button on mobile");
        });
    }
}
