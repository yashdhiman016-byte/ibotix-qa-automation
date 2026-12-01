package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.pages.ContactFormPage;
import com.ibotix.utils.Config;
import com.ibotix.utils.Steps;
import io.qameta.allure.*;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.Actions;
import org.testng.SkipException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.*;

/**
 * Contact form - form level cases (UI, empty/whitespace submit, layout, security).
 * Field-by-field cases are in {@link ContactFormFieldTests}.
 *
 * <p>Coverage:
 * <ul>
 *   <li>UI: field inventory, accessible labels, required markers, keyboard tab order, autocomplete hints,
 *       and layout on mobile, tablet and desktop viewports.</li>
 *   <li>Negative: empty form, whitespace-only data and a missing required name are all rejected.</li>
 *   <li>Edge: repeated Submit clicks, page refresh, Enter key on an incomplete form, very long message.</li>
 *   <li>Security: HTTPS for the page and the form target, no sensitive fields, and no script execution from
 *       injected markup.</li>
 * </ul>
 *
 * <p>The form is a HubSpot embed rendered inside an iframe, so every interaction with a field has to happen after
 * switching into that frame (handled by {@link ContactFormPage}); {@link #leaveFrame()} resets the context after
 * each test.
 *
 * <p>SAFETY: ContactFormPage.clickSubmit() refuses to submit unless a required name field is empty, so nothing is
 * ever sent to production. Submit is guarded because every accepted submission creates a real lead in the live
 * HubSpot account. Tests that really submit need -DallowSubmit=true and are skipped otherwise.
 */
@Epic("IBOTIX.AI website")
@Feature("Contact form")
public class ContactFormTests extends BaseTest {

    // driver() and waiter() are ThreadLocal-backed accessors from BaseTest, so each parallel test thread
    // gets its own browser session. A fresh page object is created per call to avoid sharing state across threads.
    private ContactFormPage form() {
        return new ContactFormPage(driver(), waiter());
    }

    // Always return to the top-level document so the next test does not start inside the previous iframe.
    @AfterMethod(alwaysRun = true)
    public void leaveFrame() {
        try {
            driver().switchTo().defaultContent();
        } catch (Exception ignored) {
            // The browser may already be closed or the session gone; nothing to reset in that case.
        }
    }

    // ===================== UI =====================

    // WHAT: all five inputs and the Submit button are rendered. WHY: a missing field means leads cannot be captured.
    // Expected: every field is displayed and Submit is visible and enabled.
    @Test(description = "Form shows First name, Last name, Email, Phone, Message and a Submit button")
    @Story("UI")
    @Severity(SeverityLevel.BLOCKER)
    public void ui_allFieldsAndSubmitAreShown() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Record the form's field inventory", () -> Allure.addAttachment("Form field inventory", form().inventory()));
        Steps.step("Check each field is visible", () -> {
            assertTrue(form().firstName().isDisplayed(), "First name not visible");
            assertTrue(form().lastName().isDisplayed(), "Last name not visible");
            assertTrue(form().email().isDisplayed(), "Email not visible");
            assertTrue(form().phone().isDisplayed(), "Phone not visible");
            assertTrue(form().message().isDisplayed(), "Message not visible");
        });
        Steps.step("Check the Submit button is usable", () -> {
            // The driver is already inside the form iframe here (form().open() switched into it).
            WebElement s = driver().findElement(By.cssSelector("input[type='submit'], button[type='submit']"));
            assertTrue(s.isDisplayed() && s.isEnabled(), "Submit button not usable");
        });
    }

    // WHAT: each visible input has a label, aria attribute or placeholder. WHY: accessibility for screen readers.
    // Expected: no input is left without any accessible name.
    @Test(description = "Every field has an accessible label")
    @Story("UI")
    @Severity(SeverityLevel.NORMAL)
    public void ui_fieldsHaveLabels() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Check labels", () -> {
            List<String> unlabeled = new ArrayList<>();
            for (WebElement f : form().visibleInputs()) {
                String id = f.getAttribute("id");
                // A field counts as labelled if a <label for=id> exists, or it has an aria label or a placeholder.
                boolean ok = (id != null && !id.isEmpty()
                        && !driver().findElements(By.cssSelector("label[for='" + id + "']")).isEmpty())
                        || f.getAttribute("aria-label") != null || f.getAttribute("aria-labelledby") != null
                        || f.getAttribute("placeholder") != null;
                if (!ok) unlabeled.add(String.valueOf(f.getAttribute("name")));
            }
            assertTrue(unlabeled.isEmpty(), "Fields without an accessible label: " + unlabeled);
        });
    }

    // WHAT: First name and Last name carry the HTML required attribute. WHY: it drives browser-side validation.
    // Expected: both attributes are present.
    @Test(description = "Required fields (First name, Last name) are marked required")
    @Story("UI")
    @Severity(SeverityLevel.NORMAL)
    public void ui_requiredFieldsAreMarked() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Check required attributes", () -> {
            assertNotNull(form().firstName().getAttribute("required"), "First name is not marked required");
            assertNotNull(form().lastName().getAttribute("required"), "Last name is not marked required");
        });
    }

    // WHAT: keyboard focus moves from field to field with Tab. WHY: keyboard-only users must be able to fill the form.
    // Expected: at least four distinct focus targets are visited.
    @Test(description = "Tab key moves focus through the fields in order")
    @Story("UI")
    @Severity(SeverityLevel.NORMAL)
    public void ui_tabOrder() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Click First name, then press Tab 4 times", () -> {
            form().firstName().click();
            List<String> seen = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                // activeElement() returns whichever element currently holds focus inside the iframe.
                WebElement a = driver().switchTo().activeElement();
                seen.add(a.getTagName() + ":" + a.getAttribute("name"));
                a.sendKeys(Keys.TAB);
            }
            Allure.addAttachment("Focus order", String.join(" -> ", seen));
            assertTrue(seen.stream().distinct().count() >= 4, "Focus did not move through the fields: " + seen);
        });
    }

    // WHAT: autocomplete tokens on name, email and phone. WHY: lets browsers autofill and reduces typing errors.
    // Expected: given-name, family-name, email and tel respectively.
    @Test(description = "Placeholders / autocomplete hints are set so browsers can autofill")
    @Story("UI")
    @Severity(SeverityLevel.MINOR)
    public void ui_autocompleteAttributes() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Check autocomplete attributes", () -> {
            assertEquals(form().firstName().getAttribute("autocomplete"), "given-name");
            assertEquals(form().lastName().getAttribute("autocomplete"), "family-name");
            assertEquals(form().email().getAttribute("autocomplete"), "email");
            assertEquals(form().phone().getAttribute("autocomplete"), "tel");
        });
    }

    // Supplies {label, width, height} for the responsive test: phone, tablet and desktop sizes.
    @DataProvider(name = "viewports")
    public Object[][] viewports() {
        return new Object[][]{{"Mobile 375x812", 375, 812}, {"Tablet 768x1024", 768, 1024}, {"Desktop 1440x900", 1440, 900}};
    }

    // WHAT: the form iframe fits inside the viewport at three screen sizes. WHY: most visitors use phones, and an
    // overflowing form is hard to use. Expected: frame is wide enough, not clipped horizontally, and fields are visible.
    @Test(dataProvider = "viewports", description = "Form is visible and fits the screen")
    @Story("Responsive")
    @Severity(SeverityLevel.CRITICAL)
    public void ui_formFitsViewport(String name, int w, int h) {
        title("Form fits on %s", name);
        Steps.step("Resize browser to " + name, () -> driver().manage().window().setSize(new Dimension(w, h)));
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Check the form frame is inside the viewport", () -> {
            WebElement f = form().iframe();
            // Scroll via JavaScript so the frame is on screen before its position and size are measured.
            ((JavascriptExecutor) driver()).executeScript("arguments[0].scrollIntoView({block:'center'})", f);
            Rectangle r = f.getRect();
            assertTrue(r.getWidth() > 200, "Form frame too narrow: " + r.getWidth());
            // +1 tolerates sub-pixel rounding in the reported rectangle.
            assertTrue(r.getX() >= 0 && r.getX() + r.getWidth() <= w + 1, "Form frame overflows the " + w + "px viewport: x=" + r.getX() + ", width=" + r.getWidth());
            form().switchToForm();
            assertTrue(form().email().isDisplayed());
        });
    }

    // ===================== Negative (nothing is ever sent) =====================

    // WHAT: Submit with all fields empty. WHY: the form must not create blank leads.
    // Expected: validation messages appear and no success state is reached.
    @Test(description = "Submitting an empty form is blocked with error messages")
    @Story("Negative")
    @Severity(SeverityLevel.CRITICAL)
    public void negative_emptyFormIsBlocked() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Click Submit with every field empty", () -> form().clickSubmit());
        Steps.step("Check errors are shown and the form was not accepted", () -> {
            List<String> errors = form().errors();
            Allure.addAttachment("Validation messages", String.join("\n", errors));
            assertFalse(errors.isEmpty(), "No validation error shown for an empty form");
            assertFalse(form().success(), "Empty form was accepted!");
        });
    }

    // WHAT: every field filled with spaces only. WHY: whitespace must not pass as real input.
    // Expected: an error is shown and the form is not accepted. Name fields stay effectively empty, so the guard allows the click.
    @Test(description = "Only spaces in every field is rejected")
    @Story("Negative")
    @Severity(SeverityLevel.NORMAL)
    public void negative_whitespaceOnlyIsBlocked() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type spaces in every field", () -> {
            for (WebElement f : form().visibleInputs()) form().type(f, "     ");
        });
        Steps.step("Click Submit", () -> form().clickSubmit());
        Steps.step("Check it was rejected", () -> {
            assertTrue(form().hasErrors(), "No validation error for whitespace-only data");
            assertFalse(form().success());
        });
    }

    // WHAT: all fields valid except First name. WHY: a required field must be enforced even when the rest is correct.
    // Expected: an error is shown and nothing is accepted.
    @Test(description = "Valid data in every field except First name is blocked")
    @Story("Negative")
    @Severity(SeverityLevel.NORMAL)
    public void negative_firstNameMissingIsBlocked() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill everything except First name", () -> form().fillValidExcept("firstname"));
        Steps.step("Click Submit", () -> form().clickSubmit());
        Steps.step("Check it was blocked", () -> {
            assertTrue(form().hasErrors(), "No error although First name is empty");
            assertFalse(form().success());
        });
    }

    // WHAT: all fields valid except Last name. WHY: same rule as above for the second required field.
    // Expected: an error is shown and nothing is accepted.
    @Test(description = "Valid data in every field except Last name is blocked")
    @Story("Negative")
    @Severity(SeverityLevel.NORMAL)
    public void negative_lastNameMissingIsBlocked() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill everything except Last name", () -> form().fillValidExcept("lastname"));
        Steps.step("Click Submit", () -> form().clickSubmit());
        Steps.step("Check it was blocked", () -> {
            assertTrue(form().hasErrors(), "No error although Last name is empty");
            assertFalse(form().success());
        });
    }

    // ===================== Edge =====================

    // WHAT: two rapid Submit clicks on an empty form. WHY: impatient users double-click; the form must not crash or duplicate.
    // Expected: the form stays usable and no success state appears.
    @Test(description = "Double-clicking Submit on an empty form does not break the form")
    @Story("Edge cases")
    @Severity(SeverityLevel.MINOR)
    public void edge_doubleClickSubmit() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Click Submit twice quickly", () -> {
            form().clickSubmit();
            form().clickSubmit();
        });
        Steps.step("Check the form is still usable", () -> {
            assertTrue(form().email().isDisplayed());
            assertFalse(form().success());
        });
    }

    // WHAT: reload after typing an email. WHY: typed personal data should not be silently restored.
    // Expected: the email field is empty after the refresh.
    @Test(description = "Refreshing the page clears what was typed")
    @Story("Edge cases")
    @Severity(SeverityLevel.MINOR)
    public void edge_refreshClearsForm() {
        Steps.step("Open the form and type an email", () -> {
            form().open();
            form().type(form().email(), "persist@example.com");
        });
        Steps.step("Refresh the page", () -> {
            // Leave the iframe first: refresh applies to the top-level page, then the frame is re-entered.
            driver().switchTo().defaultContent();
            driver().navigate().refresh();
            form().switchToForm();
        });
        Steps.step("Check the email field is empty", () ->
                assertTrue(form().value(form().email()).isEmpty(), "Form kept old data after refresh"));
    }

    // WHAT: Enter pressed in Email while required names are empty. WHY: keyboard submit must obey validation too.
    // Expected: no success state; the form is not accepted.
    @Test(description = "Pressing Enter in a field does not submit a form that is missing required data")
    @Story("Edge cases")
    @Severity(SeverityLevel.NORMAL)
    public void edge_enterKeyDoesNotSubmitIncompleteForm() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill Email only and press Enter", () -> {
            form().type(form().email(), "qa.automation@example.com");
            form().email().sendKeys(Keys.ENTER);
        });
        Steps.step("Check nothing was submitted", () -> assertFalse(form().success()));
    }

    // WHAT: a 10,000 character message. WHY: oversized input must not break layout or the form.
    // Expected: no success, form still visible, and the page has no horizontal overflow.
    @Test(description = "Pasting 10,000 characters in the message box does not break the form")
    @Story("Edge cases")
    @Severity(SeverityLevel.NORMAL)
    public void edge_hugeMessage() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Paste 10,000 characters and click Submit (First name empty)", () -> {
            form().type(form().message(), "A".repeat(10_000));
            form().clickSubmit();
        });
        Steps.step("Check the form still works and shows no horizontal overflow", () -> {
            assertFalse(form().success());
            assertTrue(form().email().isDisplayed());
            // Compare scrollable width with visible width inside the frame; scrollWidth > clientWidth means overflow.
            long sw = ((Number) ((JavascriptExecutor) driver()).executeScript("return document.documentElement.scrollWidth")).longValue();
            long cw = ((Number) ((JavascriptExecutor) driver()).executeScript("return document.documentElement.clientWidth")).longValue();
            // Small tolerance for rounding.
            assertTrue(sw <= cw + 2, "Huge message caused horizontal overflow");
        });
    }

    // ===================== Security (form level) =====================

    // WHAT: protocol of the page, the iframe source and every form action. WHY: personal data must not travel unencrypted.
    // Expected: all of them use https (an empty action is accepted because HubSpot submits via script).
    @Test(description = "Form is loaded over HTTPS and posts to HTTPS")
    @Story("Security")
    @Severity(SeverityLevel.CRITICAL)
    public void security_formUsesHttps() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Check page and form frame use HTTPS", () -> {
            driver().switchTo().defaultContent();
            assertTrue(driver().getCurrentUrl().startsWith("https://"));
            String src = form().iframe().getAttribute("src");
            assertTrue(src.startsWith("https://"), "Form frame is not HTTPS: " + src);
        });
        Steps.step("Check no form posts to an insecure URL", () -> {
            form().switchToForm();
            for (WebElement f : driver().findElements(By.tagName("form"))) {
                String action = f.getAttribute("action");
                assertTrue(action == null || action.isEmpty() || action.startsWith("https://"), "Insecure form action: " + action);
            }
        });
    }

    // WHAT: absence of password, card and SSN-like inputs. WHY: a contact form should not collect sensitive data.
    // Expected: no such fields exist.
    @Test(description = "Form does not ask for a password or other sensitive data")
    @Story("Security")
    @Severity(SeverityLevel.NORMAL)
    public void security_noSensitiveFields() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Check for password / card-like fields", () -> {
            assertTrue(driver().findElements(By.cssSelector("input[type=password]")).isEmpty(), "Password field present");
            // The "i" flag makes the attribute match case-insensitive.
            assertTrue(driver().findElements(By.cssSelector("input[name*='card' i], input[name*='ssn' i]")).isEmpty(),
                    "Card/SSN-like field present");
        });
    }

    // WHAT: script markup typed into every field, then a blocked submit. WHY: reflected input must never execute (XSS).
    // Expected: no JavaScript alert dialog appears.
    @Test(description = "Form frame cannot be abused: no unexpected scripts run in the frame after typing")
    @Story("Security")
    @Severity(SeverityLevel.NORMAL)
    public void security_noJavascriptDialogAfterTyping() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type an alert payload in every field and click Submit (First name empty)", () -> {
            for (WebElement f : form().visibleInputs()) form().type(f, "<script>alert(1)</script>");
            // Clear First name again so the submit guard permits the click and nothing is really sent.
            form().type(form().firstName(), "");
            form().clickSubmit();
        });
        Steps.step("Check no alert dialog appeared", () -> {
            try {
                driver().switchTo().alert();
                fail("A JavaScript alert appeared - XSS executed");
            } catch (NoAlertPresentException expected) {
                // good
            }
        });
    }

    // ===================== Real submissions: OFF unless -DallowSubmit=true =====================

    // Skips (rather than fails) the test unless real submissions were explicitly enabled, so default runs
    // never create leads in the production HubSpot account.
    private void requireSubmitAllowed() {
        if (!Config.ALLOW_SUBMIT) {
            throw new SkipException("Skipped on purpose: this would send a real lead to the PRODUCTION contact form. "
                    + "Run with -DallowSubmit=true to enable.");
        }
    }

    // WHAT: a fully valid submission. WHY: this is the core business flow; if it fails, leads are lost.
    // Expected: the success message appears. Runs only with -DallowSubmit=true.
    @Test(description = "REAL SUBMISSION: valid data is accepted and a success message appears")
    @Story("Positive (real submission)")
    @Severity(SeverityLevel.BLOCKER)
    public void positive_validSubmission() {
        requireSubmitAllowed();
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill all fields with valid test data", () -> form().fillValidExcept());
        Steps.step("Click Submit (real)", () -> form().clickSubmitForReal());
        Steps.step("Check the success message", () -> waiter().until(d -> form().success()));
    }

    // WHAT: valid submission whose message carries XSS and SQL-injection text. WHY: stored or reflected payloads
    // must be neutralised. Expected: nothing executes and no database error text is shown. Runs only with -DallowSubmit=true.
    @Test(description = "REAL SUBMISSION: a script/SQL payload with a valid email is handled safely")
    @Story("Security (real submission)")
    @Severity(SeverityLevel.CRITICAL)
    public void security_payloadWithValidDataSubmitted() {
        requireSubmitAllowed();
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill valid data with payload text in name and message", () -> {
            form().fillValidExcept();
            form().type(form().message(), "<img src=x onerror=window.__xss=1> ' OR 1=1--");
        });
        Steps.step("Click Submit (real)", () -> form().clickSubmitForReal());
        Steps.step("Check nothing executed and no database error leaked", () -> {
            // The payload sets window.__xss if it runs; null means it stayed inert text.
            assertNull(((JavascriptExecutor) driver()).executeScript("return window.__xss"), "Payload executed");
            assertFalse(driver().getPageSource().toLowerCase().contains("sql syntax"), "Database error leaked");
        });
    }
}
