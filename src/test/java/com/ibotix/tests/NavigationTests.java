package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Config;
import com.ibotix.utils.Steps;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.By;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

@Epic("IBOTIX.AI website")
@Feature("Navigation")
public class NavigationTests extends BaseTest {

    @DataProvider(name = "menus")
    public Object[][] menus() {
        return Config.NAV_MENUS;
    }

    @DataProvider(name = "pages")
    public Object[][] pages() {
        return Config.PAGES.stream().map(p -> new Object[]{p}).toArray(Object[][]::new);
    }

    @Test(dataProvider = "menus", description = "Top-nav dropdown opens and lists its links")
    @Severity(SeverityLevel.CRITICAL)
    public void dropdownOpens(String menu, String hrefPrefix) {
        title("%s menu opens and lists its links", menu);
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Click menu: " + menu, () ->
                driver().findElement(By.xpath("//nav//button[normalize-space()='" + menu + "']")).click());
        Steps.step("Verify dropdown links under " + hrefPrefix, () -> {
            By links = By.cssSelector("a[href^='" + hrefPrefix + "']");
            assertTrue(visible(links), "No visible links starting with " + hrefPrefix + " after opening " + menu);
        });
    }

    @Test(dataProvider = "menus", description = "Clicking the first dropdown link navigates to a working page")
    @Severity(SeverityLevel.CRITICAL)
    public void dropdownLinkNavigates(String menu, String hrefPrefix) {
        title("First link in the %s menu opens a working page", menu);
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Open menu: " + menu, () ->
                driver().findElement(By.xpath("//nav//button[normalize-space()='" + menu + "']")).click());
        final String[] target = new String[1];
        Steps.step("Click first link under " + hrefPrefix, () -> {
            By links = By.cssSelector("a[href^='" + hrefPrefix + "']");
            assertTrue(visible(links));
            var link = driver().findElements(links).stream().filter(e -> e.isDisplayed()).findFirst().orElseThrow();
            target[0] = link.getAttribute("href");
            link.click();
        });
        Steps.step("Verify navigated to " + target[0], () ->
                waiter().until(d -> d.getCurrentUrl().startsWith(target[0].split("\\?")[0])));
    }

    @Test(dataProvider = "pages", description = "Every page loads with a title, visible content and no error page")
    @Severity(SeverityLevel.BLOCKER)
    public void pageLoads(String path) {
        title("Page loads: %s", path);
        Steps.step("Open " + path, () -> open(path));
        Steps.step("Verify page rendered", () -> {
            String title = driver().getTitle();
            assertFalse(title == null || title.isBlank(), "Empty title on " + path);
            assertFalse(title.toLowerCase().contains("404"), "404 page on " + path);
            String body = driver().findElement(By.tagName("body")).getText();
            assertTrue(body.length() > 100, "Page looks empty: " + path);
            assertFalse(body.toLowerCase().contains("this page could not be found"), "Not-found page: " + path);
        });
    }

    @Test(description = "Unknown URL shows a not-found page instead of crashing")
    @Severity(SeverityLevel.NORMAL)
    public void notFoundPage() {
        Steps.step("Open a non-existent URL", () -> open("/this-page-does-not-exist-qa"));
        Steps.step("Verify not-found content", () -> {
            String body = driver().findElement(By.tagName("body")).getText().toLowerCase();
            assertTrue(body.contains("404") || body.contains("not found"), "No 404 message shown");
        });
    }
}
