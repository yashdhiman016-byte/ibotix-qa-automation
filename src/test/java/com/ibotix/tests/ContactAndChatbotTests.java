package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Steps;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

/**
 * Checks for the Contact page and the IBOTIX Copilot chatbot widget.
 * The tests use driver(), a ThreadLocal accessor, so they stay safe under parallel execution.
 */
@Epic("IBOTIX.AI website")
public class ContactAndChatbotTests extends BaseTest {

    // Checks that office information is published, so customers can find the right location.
    // Expected: page text mentions India, USA, Middle East and the cities Greater Noida and Cheyenne.
    @Feature("Contact page")
    @Test(description = "Contact page shows the India, USA and Middle East offices")
    @Severity(SeverityLevel.NORMAL)
    public void officeAddresses() {
        Steps.step("Open contact page", () -> open("/company/contact-us"));
        Steps.step("Verify India / USA / Middle East offices", () -> {
            // Lower-case the page text and each expected string so the comparison is case-insensitive
            String body = driver().findElement(By.tagName("body")).getText().toLowerCase();
            for (String s : new String[]{"India", "USA", "Middle East", "Greater Noida", "Cheyenne"}) {
                assertTrue(body.contains(s.toLowerCase()), "Missing on contact page: " + s);
            }
        });
    }

    // Checks the Copilot chatbot lifecycle, a customer support entry point.
    // Expected: the panel shows a message box, title and Send button, and disappears after closing.
    @Feature("Chatbot")
    @Test(description = "Chatbot button opens the IBOTIX Copilot panel and it can be closed")
    @Severity(SeverityLevel.CRITICAL)
    public void chatbotOpensAndCloses() {
        Steps.step("Open home page", () -> open("/"));
        Steps.step("Click 'Open chatbot'", () ->
                waiter().until(d -> d.findElement(By.cssSelector("button[aria-label='Open chatbot']"))).click());
        Steps.step("Verify chat panel is shown", () -> {
            assertTrue(visible(By.cssSelector("input[placeholder='Write a message']")), "Message box not shown");
            assertTrue(driver().findElement(By.tagName("body")).getText().contains("IBOTIX Copilot"));
            assertTrue(visible(By.cssSelector("button[aria-label='Send message']")), "Send button not shown");
        });
        Steps.step("Click 'Close chatbot'", () ->
                driver().findElement(By.cssSelector("button[aria-label='Close chatbot']")).click());
        Steps.step("Verify chat panel closed", () ->
                waiter().until(d -> d.findElements(By.cssSelector("input[placeholder='Write a message']")).isEmpty()
                        || !d.findElement(By.cssSelector("input[placeholder='Write a message']")).isDisplayed()));
    }

    // Checks that the chatbot launcher is present outside the home page.
    // Expected: the Open chatbot button is visible on pricing, product and use-case pages.
    @Feature("Chatbot")
    @Test(description = "Chatbot is available on inner pages too")
    @Severity(SeverityLevel.NORMAL)
    public void chatbotOnInnerPages() {
        for (String p : new String[]{"/company/pricing", "/product/ibotix-hire", "/use-case/banking"}) {
            Steps.step("Open " + p, () -> open(p));
            Steps.step("Verify chatbot button on " + p, () ->
                    assertTrue(visible(By.cssSelector("button[aria-label='Open chatbot']")), "No chatbot button on " + p));
        }
    }
}
