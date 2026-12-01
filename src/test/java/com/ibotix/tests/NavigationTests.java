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

/**
 * Navigation checks: top-menu dropdowns, links inside them, loading of every known page
 * and the not-found page. Page and menu lists come from Config so they are maintained in one place.
 *
 * Browser access goes through driver(), a ThreadLocal accessor, which keeps parallel runs isolated.
 */
@Epic("IBOTIX.AI website")
@Feature("Navigation")
public class NavigationTests extends BaseTest {

    // Supplies each top-nav menu as (menu label, expected href prefix of its links).
    @DataProvider(name = "menus")
    public Object[][] menus() {
        return Config.NAV_MENUS;
    }

    // Supplies every site path from Config.PAGES, one test invocation per path.
    @DataProvider(name = "pages")
    public Object[][] pages() {
        return Config.PAGES.stream().map(p -> new Object[]{p}).toArray(Object[][]::new);
    }

    // Checks that each top-nav menu opens on click. Users reach all products and solutions this way.
    // Expected: at least one visible link with the menu's href prefix appears.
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

    // Checks that a dropdown link is actually clickable and leads somewhere, not just visible.
    // Expected: after clicking the first visible link the URL starts with that link's href.
    @Test(dataProvider = "menus", description = "Clicking the first dropdown link navigates to a working page")
    @Severity(SeverityLevel.CRITICAL)
    public void dropdownLinkNavigates(String menu, String hrefPrefix) {
        title("First link in the %s menu opens a working page", menu);
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Open menu: " + menu, () ->
                driver().findElement(By.xpath("//nav//button[normalize-space()='" + menu + "']")).click());
        // Single-element array lets the lambdas below share a value (locals must be effectively final)
        final String[] target = new String[1];
        Steps.step("Click first link under " + hrefPrefix, () -> {
            By links = By.cssSelector("a[href^='" + hrefPrefix + "']");
            assertTrue(visible(links));
            var link = driver().findElements(links).stream().filter(e -> e.isDisplayed()).findFirst().orElseThrow();
            target[0] = link.getAttribute("href");
            link.click();
        });
        Steps.step("Verify navigated to " + target[0], () ->
                // Query string is stripped so tracking parameters do not break the comparison
                waiter().until(d -> d.getCurrentUrl().startsWith(target[0].split("\\?")[0])));
    }

    // Smoke test for every page in Config.PAGES. A blank or error page is a release blocker.
    // Expected: non-empty title without "404", body text over 100 characters, no not-found message.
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
            // 100 characters is a rough threshold that separates real content from an empty shell
            assertTrue(body.length() > 100, "Page looks empty: " + path);
            assertFalse(body.toLowerCase().contains("this page could not be found"), "Not-found page: " + path);
        });
    }

    // Checks error handling for invalid URLs, which users and crawlers hit regularly.
    // Expected: the page text contains "404" or "not found".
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
