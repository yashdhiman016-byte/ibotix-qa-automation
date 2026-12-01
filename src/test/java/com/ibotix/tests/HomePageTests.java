package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Config;
import com.ibotix.utils.Steps;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

/**
 * Smoke and core-UI checks for the IBOTIX.AI home page: title, hero headline, header,
 * primary calls to action, footer legal links and logo navigation.
 *
 * Every test obtains the browser through driver(), which returns the ThreadLocal WebDriver
 * of the current thread, so tests can run in parallel without sharing a browser session.
 */
@Epic("IBOTIX.AI website")
@Feature("Home page")
public class HomePageTests extends BaseTest {

    // Checks the browser tab title of the home page. A wrong or empty title hurts SEO and
    // branding. Expected: the title contains "IBOTIX" (compared case-insensitively).
    @Test(description = "Home page loads with the correct title")
    @Severity(SeverityLevel.BLOCKER)
    public void homePageTitle() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Verify title", () -> {
            // Upper-case both sides of the comparison so title casing does not matter
            assertTrue(driver().getTitle().toUpperCase().contains("IBOTIX"), "Title was: " + driver().getTitle());
        });
    }

    // Checks the hero heading. A single visible H1 is expected for accessibility and SEO.
    // Expected: exactly one H1, displayed, containing "Enterprise Agentic AI Solutions".
    @Test(description = "Hero section shows exactly one H1 with the headline")
    @Severity(SeverityLevel.CRITICAL)
    public void heroHeadline() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Verify single visible H1", () -> {
            assertEquals(driver().findElements(By.tagName("h1")).size(), 1, "Expected exactly one h1");
            WebElement h1 = driver().findElement(By.tagName("h1"));
            assertTrue(h1.isDisplayed());
            assertTrue(h1.getText().contains("Enterprise Agentic AI Solutions"), "H1: " + h1.getText());
        });
    }

    // Checks the main header contents. These elements are the primary site navigation.
    // Expected: logo link, every menu in Config.NAV_MENUS, and a Contact Sales link to the contact page.
    @Test(description = "Header shows logo, 4 menu buttons and the Contact Sales CTA")
    @Severity(SeverityLevel.CRITICAL)
    public void headerElements() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Verify logo link", () -> {
            // "banner" is included because the header may be exposed with the banner role
            WebElement logo = driver().findElement(By.cssSelector("header a[href='/'], banner a[href='/']"));
            assertTrue(logo.isDisplayed());
        });
        Steps.step("Verify menu buttons", () -> {
            for (String[] menu : Config.NAV_MENUS) {
                // normalize-space() ignores stray whitespace around the button label
                By by = By.xpath("//nav//button[normalize-space()='" + menu[0] + "']");
                assertTrue(visible(by), "Missing nav button: " + menu[0]);
            }
        });
        Steps.step("Verify Contact Sales CTA", () -> {
            WebElement cta = driver().findElement(By.xpath("//a[normalize-space()='Contact Sales']"));
            assertTrue(cta.isDisplayed());
            assertTrue(cta.getAttribute("href").endsWith("/company/contact-us"));
        });
    }

    // Checks the main conversion button on the home page. A broken CTA loses leads.
    // Expected: clicking Book a Demo opens a URL containing /company/contact-us.
    @Test(description = "Book a Demo CTA leads to the contact page")
    @Severity(SeverityLevel.CRITICAL)
    public void bookDemoCta() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Click Book a Demo", () ->
                driver().findElement(By.xpath("//a[normalize-space()='Book a Demo']")).click());
        Steps.step("Verify contact page opened", () -> {
            waiter().until(d -> d.getCurrentUrl().contains("/company/contact-us"));
            assertTrue(driver().getCurrentUrl().contains("/company/contact-us"));
        });
    }

    // Checks the header CTA used from every page. It is a key lead-generation path.
    // Expected: clicking Contact Sales navigates to /company/contact-us.
    @Test(description = "Contact Sales CTA in header leads to the contact page")
    @Severity(SeverityLevel.CRITICAL)
    public void contactSalesCta() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Click Contact Sales", () ->
                driver().findElement(By.xpath("//a[normalize-space()='Contact Sales']")).click());
        Steps.step("Verify contact page opened", () ->
                waiter().until(d -> d.getCurrentUrl().contains("/company/contact-us")));
    }

    // Checks the hero Explore Products button. The behaviour may be a scroll or a menu opening,
    // so either outcome is accepted. Expected: button is enabled and the page scrolls or product links appear.
    @Test(description = "Explore Products button works (scrolls or opens the Products menu)")
    @Severity(SeverityLevel.NORMAL)
    public void exploreProductsButton() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Click Explore Products", () -> {
            WebElement btn = driver().findElement(By.xpath("//button[normalize-space()='Explore Products']"));
            assertTrue(btn.isDisplayed() && btn.isEnabled());
            btn.click();
        });
        Steps.step("Verify it scrolled the page or opened the Products menu", () -> {
            // Scrolling more than 50px is treated as a real scroll (ignores tiny layout shifts)
            waiter().until(d -> ((Number) js("return window.scrollY")).doubleValue() > 50
                    || d.findElements(By.cssSelector("a[href^='/product/']")).stream().anyMatch(WebElement::isDisplayed));
        });
    }

    // Checks legal links in the footer, which are required for compliance.
    // Expected: links to /privacy-policy and /terms-of-service exist in the DOM.
    @Test(description = "Footer shows Privacy Policy and Terms of Service links")
    @Severity(SeverityLevel.NORMAL)
    public void footerLegalLinks() {
        Steps.step("Open home page and scroll to footer", () -> {
            open("/");
            js("window.scrollTo(0, document.body.scrollHeight)");
        });
        Steps.step("Verify legal links exist", () -> {
            assertFalse(driver().findElements(By.cssSelector("a[href='/privacy-policy']")).isEmpty(), "Privacy link missing");
            assertFalse(driver().findElements(By.cssSelector("a[href='/terms-of-service']")).isEmpty(), "Terms link missing");
        });
    }

    // Checks the standard logo-to-home navigation from a non-home page.
    // Expected: after clicking the logo the URL equals the base URL plus "/".
    @Test(description = "Logo click returns to the home page from an inner page")
    @Severity(SeverityLevel.NORMAL)
    public void logoReturnsHome() {
        Steps.step("Open About Us", () -> open("/company/about-us"));
        Steps.step("Click logo", () -> driver().findElement(By.cssSelector("a[href='/']")).click());
        Steps.step("Verify on home page", () ->
                waiter().until(d -> d.getCurrentUrl().equals(Config.BASE_URL + "/")));
    }
}
