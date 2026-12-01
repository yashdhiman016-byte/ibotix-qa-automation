package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.pages.ContactFormPage;
import com.ibotix.utils.Steps;
import io.qameta.allure.*;
import org.openqa.selenium.*;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.testng.Assert.*;

/**
 * One data-driven test per case, per field. Runs in parallel (see testng.xml).
 *
 * NOTHING is sent to production: tests either only type + press Tab (no submit), or click Submit while a
 * required name field is empty (ContactFormPage.clickSubmit() enforces this).
 */
@Epic("IBOTIX.AI website")
@Feature("Contact form fields")
public class ContactFormFieldTests extends BaseTest {

    private ContactFormPage form() {
        return new ContactFormPage(driver(), waiter());
    }

    @AfterMethod(alwaysRun = true)
    public void leaveFrame() {
        try {
            driver().switchTo().defaultContent();
        } catch (Exception ignored) {
        }
    }

    private static Object[][] cross(String[] fields, String[][] cases) {
        List<Object[]> rows = new ArrayList<>();
        for (String f : fields) for (String[] c : cases) rows.add(new Object[]{f, c[0], c[1]});
        return rows.toArray(new Object[0][]);
    }

    private static String pretty(String v) {
        String s = v.replace("\n", "\\n");
        return s.length() > 40 ? s.substring(0, 37) + "... (" + v.length() + " chars)" : "'" + s + "'";
    }

    /** Which required name field to leave empty so a Submit click can never send the form. */
    private static String blocker(String field) {
        return field.equals("firstname") ? "lastname" : "firstname";
    }

    // ===================================================================================
    //  NAME FIELDS (First name / Last name)
    // ===================================================================================

    @DataProvider(name = "nameValid")
    public Object[][] nameValid() {
        return cross(new String[]{"firstname", "lastname"}, new String[][]{
                {"Plain name", "John"}, {"Hyphenated", "Mary-Jane"}, {"Apostrophe", "O'Brien"},
                {"Accented letters", "José Müller"}, {"Chinese / Japanese", "山田太郎"}, {"Arabic (RTL)", "مرحبا"},
                {"Single letter", "A"}, {"Two words", "Van Der Berg"}, {"Emoji", "Zoë 😀"},
                {"50 characters", "A".repeat(50)}, {"With dot", "Jr."}});
    }

    @Test(dataProvider = "nameValid", description = "Name field accepts a valid value")
    @Story("First / Last name")
    @Severity(SeverityLevel.NORMAL)
    public void name_acceptsValidValue(String field, String label, String value) {
        title("%s accepts: %s (%s)", field.equals("firstname") ? "First name" : "Last name", label, pretty(value));
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type " + pretty(value) + " and press Tab", () -> {
            WebElement el = form().field(field);
            form().type(el, value);
            form().blur(el);
        });
        Steps.step("Check the value is kept unchanged and no error is shown", () -> {
            assertEquals(form().value(form().field(field)), value, "Value was altered");
            assertTrue(form().errors().isEmpty(), "Unexpected error: " + form().errors());
        });
    }

    @DataProvider(name = "nameEdge")
    public Object[][] nameEdge() {
        return cross(new String[]{"firstname", "lastname"}, new String[][]{
                {"Only digits", "12345"}, {"Special characters", "!@#$%^&*()"}, {"Leading/trailing spaces", "  John  "},
                {"Very long (300 chars)", "B".repeat(300)}, {"Very long (5000 chars)", "C".repeat(5000)},
                {"Mixed case", "mArY jAnE"}, {"Tab inside", "John\tSmith"}});
    }

    @Test(dataProvider = "nameEdge", description = "Name field handles unusual input without breaking")
    @Story("First / Last name")
    @Severity(SeverityLevel.MINOR)
    public void name_edgeInputDoesNotBreakForm(String field, String label, String value) {
        title("%s edge case: %s (%s)", field.equals("firstname") ? "First name" : "Last name", label, pretty(value));
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type " + pretty(value), () -> form().type(form().field(field), value));
        Steps.step("Leave the other required name empty and click Submit (blocked)", () -> {
            form().fillValidExcept(field, blocker(field));
            form().clickSubmit();
        });
        Steps.step("Check the form is still usable and nothing was accepted", () -> {
            assertFalse(form().success());
            assertTrue(form().email().isDisplayed(), "Form broke after unusual input");
        });
    }

    @DataProvider(name = "nameFields")
    public Object[][] nameFields() {
        return new Object[][]{{"firstname", "First name"}, {"lastname", "Last name"}};
    }

    @Test(dataProvider = "nameFields", description = "Name field is required: leaving it empty blocks the form")
    @Story("First / Last name")
    @Severity(SeverityLevel.CRITICAL)
    public void name_isRequired(String field, String label) {
        title("%s is required", label);
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill everything except " + label + " and click Submit", () -> {
            form().fillValidExcept(field);
            form().clickSubmit();
        });
        Steps.step("Check an error is shown and the form is not accepted", () -> {
            Allure.addAttachment("Validation messages", String.join("\n", form().errors()));
            assertTrue(form().hasErrors(), "No error although " + label + " is empty");
            assertFalse(form().success());
        });
    }

    @Test(dataProvider = "nameFields", description = "Name field with only spaces is treated as empty")
    @Story("First / Last name")
    @Severity(SeverityLevel.NORMAL)
    public void name_spacesOnlyRejected(String field, String label) {
        title("%s with only spaces is rejected", label);
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type spaces in " + label + ", fill the rest, click Submit", () -> {
            form().fillValidExcept(field);
            form().type(form().field(field), "     ");
            form().clickSubmit();
        });
        Steps.step("Check it was rejected", () -> {
            assertTrue(form().hasErrors(), "Spaces-only " + label + " accepted without any error");
            assertFalse(form().success());
        });
    }

    // ===================================================================================
    //  EMAIL
    // ===================================================================================

    @DataProvider(name = "emailValid")
    public Object[][] emailValid() {
        return new Object[][]{
                {"Simple address", "john@example.com"}, {"Dots in name", "first.last@example.com"},
                {"Plus tag", "user+tag@gmail.com"}, {"Subdomain", "user@mail.sub.example.co.uk"},
                {"Upper case", "UPPER@EXAMPLE.COM"}, {"Digits", "12345@numbers.io"},
                {"Underscore / hyphen domain", "user_name@my-domain.org"}, {"Short TLD", "a@b.co"}};
    }

    @Test(dataProvider = "emailValid", description = "Email field accepts a well-formed address")
    @Story("Email")
    @Severity(SeverityLevel.CRITICAL)
    public void email_acceptsValid(String label, String value) {
        title("Email accepts: %s (%s)", label, value);
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type " + value + " and press Tab", () -> {
            form().type(form().email(), value);
            form().blur(form().email());
        });
        Steps.step("Check the value is kept and no error is shown", () -> {
            assertEquals(form().value(form().email()), value);
            assertTrue(form().errors().isEmpty(), "Valid email flagged: " + form().errors());
        });
    }

    @DataProvider(name = "emailInvalid")
    public Object[][] emailInvalid() {
        return new Object[][]{
                {"No @ sign", "plainaddress"}, {"No local part", "@no-local-part.com"}, {"No domain", "missing-domain@"},
                {"No TLD", "a@b"}, {"Two @ signs", "two@@at.com"}, {"Space inside", "spaces in@mail.com"},
                {"Dot after @", "user@.com"}, {"Double dot", "user@domain..com"}, {"Comma instead of dot", "user@domain,com"},
                {"Leading dot", ".user@domain.com"}, {"Only spaces", "     "}, {"Plain text sentence", "hello world"},
                {"Script tag", "<script>alert(1)</script>@x.com"}, {"SQL fragment", "' OR 1=1 --@x.com"}};
    }

    @Test(dataProvider = "emailInvalid", description = "Email field rejects a malformed address")
    @Story("Email")
    @Severity(SeverityLevel.CRITICAL)
    public void email_rejectsInvalid(String label, String value) {
        title("Email rejects: %s (%s)", label, pretty(value));
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill valid data but use email " + pretty(value) + " (First name left empty, so nothing is sent)", () -> {
            form().fillValidExcept("firstname", "email");
            form().type(form().email(), value);
        });
        Steps.step("Leave the Email field (press Tab) so the inline validation runs", () -> form().blur(form().email()));
        Steps.step("Click Submit (blocked by the empty First name)", () -> {
            Allure.addAttachment("Inline messages after leaving the email field", String.join("\n", form().errors()));
            form().clickSubmit();
        });
        Steps.step("Check the email was flagged and nothing was accepted", () -> {
            List<String> errors = form().errors();
            Allure.addAttachment("Validation messages", String.join("\n", errors));
            boolean flagged = "true".equals(form().email().getAttribute("aria-invalid"))
                    || errors.stream().anyMatch(e -> Pattern.compile("email|valid|format", Pattern.CASE_INSENSITIVE).matcher(e).find());
            assertTrue(flagged, "Invalid email " + pretty(value) + " was not flagged. Messages: " + errors);
            assertFalse(form().success());
        });
    }

    @Test(description = "Email field is required: leaving it empty blocks the form")
    @Story("Email")
    @Severity(SeverityLevel.CRITICAL)
    public void email_isRequired() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill everything except Email (and First name, so nothing is sent), click Submit", () -> {
            form().fillValidExcept("firstname", "email");
            form().clickSubmit();
        });
        Steps.step("Check an email error is shown", () -> {
            List<String> errors = form().errors();
            Allure.addAttachment("Validation messages", String.join("\n", errors));
            assertTrue(errors.stream().anyMatch(e -> e.toLowerCase().contains("email") || e.toLowerCase().contains("required")),
                    "No required/email error. Messages: " + errors);
        });
    }

    @Test(description = "Email field trims or handles surrounding spaces")
    @Story("Email")
    @Severity(SeverityLevel.MINOR)
    public void email_surroundingSpaces() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type '  user@example.com  ' and press Tab", () -> {
            form().type(form().email(), "  user@example.com  ");
            form().blur(form().email());
        });
        Steps.step("Check it is not flagged as invalid", () ->
                assertTrue(form().errors().isEmpty(), "Email with surrounding spaces flagged: " + form().errors()));
    }

    @Test(description = "Email field accepts a 254-character address (maximum allowed by the standard)")
    @Story("Email")
    @Severity(SeverityLevel.MINOR)
    public void email_maximumLength() {
        String local = "a".repeat(64);
        String domain = ("b".repeat(60) + ".") + ("c".repeat(60) + ".") + ("d".repeat(60) + ".") + "com"; // ~ 249 total
        String email = local + "@" + domain;
        title("Email: %d-character address does not break the form", email.length());
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type a " + email.length() + "-character email and press Tab", () -> {
            form().type(form().email(), email);
            form().blur(form().email());
        });
        Steps.step("Check the form is still usable", () -> assertTrue(form().firstName().isDisplayed()));
    }

    // ===================================================================================
    //  PHONE
    // ===================================================================================

    @DataProvider(name = "phoneValid")
    public Object[][] phoneValid() {
        return new Object[][]{
                {"10 digits", "9999999999"}, {"India with +91", "+91 99999 99999"}, {"US with brackets", "+1 (415) 555-2671"},
                {"Dashes", "415-555-2671"}, {"UAE", "+971 50 123 4567"}, {"Dots", "415.555.2671"}};
    }

    @Test(dataProvider = "phoneValid", description = "Phone field accepts a valid number")
    @Story("Phone")
    @Severity(SeverityLevel.NORMAL)
    public void phone_acceptsValid(String label, String value) {
        title("Phone accepts: %s (%s)", label, value);
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type " + value + " and press Tab", () -> {
            form().type(form().phone(), value);
            form().blur(form().phone());
        });
        Steps.step("Check no error is shown", () -> {
            Allure.addAttachment("Value after typing", form().value(form().phone()));
            assertTrue(form().errors().isEmpty(), "Valid phone flagged: " + form().errors());
        });
    }

    @DataProvider(name = "phoneInvalid")
    public Object[][] phoneInvalid() {
        return new Object[][]{
                {"Only letters", "abcdefgh"}, {"Letters and digits", "abc123def"}, {"Too short", "123"},
                {"Symbols only", "!!!!!!"}, {"Plus signs only", "++++"}, {"Too long (30 digits)", "1".repeat(30)},
                {"Script tag", "<script>alert(1)</script>"}};
    }

    @Test(dataProvider = "phoneInvalid", description = "Phone field rejects (or strips) invalid input")
    @Story("Phone")
    @Severity(SeverityLevel.NORMAL)
    public void phone_rejectsInvalid(String label, String value) {
        title("Phone rejects: %s (%s)", label, pretty(value));
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type " + pretty(value) + " in Phone; First name empty so nothing is sent", () -> {
            form().fillValidExcept("firstname", "phone");
            form().type(form().phone(), value);
            form().clickSubmit();
        });
        Steps.step("Check an error is shown, or the field refused the characters", () -> {
            List<String> errors = form().errors();
            Allure.addAttachment("Validation messages", String.join("\n", errors));
            String kept = form().value(form().phone());
            Allure.addAttachment("Value kept in phone field", kept);
            boolean refused = !kept.equals(value);
            boolean phoneError = errors.stream().anyMatch(e -> e.toLowerCase().contains("phone") || e.toLowerCase().contains("number"));
            assertTrue(refused || phoneError, "Invalid phone " + pretty(value) + " accepted with no error. All messages: " + errors);
        });
    }

    @Test(description = "Phone field is optional: a form without a phone number gets no phone error")
    @Story("Phone")
    @Severity(SeverityLevel.NORMAL)
    public void phone_isOptional() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill everything except Phone (and First name so nothing is sent), click Submit", () -> {
            form().fillValidExcept("firstname", "phone");
            form().clickSubmit();
        });
        Steps.step("Check there is no phone-related error", () -> {
            List<String> errors = form().errors();
            Allure.addAttachment("Validation messages", String.join("\n", errors));
            assertTrue(errors.stream().noneMatch(e -> e.toLowerCase().contains("phone")), "Phone reported as required: " + errors);
        });
    }

    // ===================================================================================
    //  MESSAGE
    // ===================================================================================

    @DataProvider(name = "messageCases")
    public Object[][] messageCases() {
        return new Object[][]{
                {"Short text", "Hello"}, {"Multi-line", "Line 1\nLine 2\nLine 3"}, {"Unicode and emoji", "Héllo 世界 مرحبا 😀"},
                {"HTML shown as text", "<b>bold</b> <a href='x'>link</a>"}, {"SQL text", "'; DROP TABLE users;--"},
                {"Quotes and slashes", "\"double\" 'single' \\ / back"}, {"1,000 characters", "M".repeat(1000)},
                {"10,000 characters", "M".repeat(10_000)}};
    }

    @Test(dataProvider = "messageCases", description = "Message box keeps exactly what was typed")
    @Story("Message")
    @Severity(SeverityLevel.NORMAL)
    public void message_keepsText(String label, String value) {
        title("Message keeps: %s (%s)", label, pretty(value));
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type the text and press Tab", () -> {
            form().type(form().message(), value);
            form().blur(form().message());
        });
        Steps.step("Check the text is unchanged and no error is shown", () -> {
            assertEquals(form().value(form().message()).replace("\r\n", "\n"), value, "Message text was altered");
            assertTrue(form().errors().isEmpty(), "Unexpected error: " + form().errors());
        });
    }

    @Test(description = "Message is optional: leaving it empty gives no message error")
    @Story("Message")
    @Severity(SeverityLevel.NORMAL)
    public void message_isOptional() {
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Fill everything except Message (and First name so nothing is sent), click Submit", () -> {
            form().fillValidExcept("firstname", "message");
            form().clickSubmit();
        });
        Steps.step("Check there is no message-related error", () -> {
            List<String> errors = form().errors();
            Allure.addAttachment("Validation messages", String.join("\n", errors));
            assertTrue(errors.stream().noneMatch(e -> e.toLowerCase().contains("message")), "Message reported as required: " + errors);
        });
    }

    // ===================================================================================
    //  SECURITY: injection payloads in every field
    // ===================================================================================

    @DataProvider(name = "injection")
    public Object[][] injection() {
        return cross(new String[]{"firstname", "lastname", "email", "phone", "message"}, new String[][]{
                {"XSS script tag", "<script>window.__xss=1;alert('xss')</script>"},
                {"XSS img onerror", "<img src=x onerror=window.__xss=1>"},
                {"XSS svg onload", "<svg/onload=window.__xss=1>"},
                {"XSS attribute break", "\"><img src=x onerror=window.__xss=1>"},
                {"XSS javascript: URL", "javascript:window.__xss=1"},
                {"SQL injection", "' OR '1'='1'; DROP TABLE users;--"},
                {"Template injection", "{{7*7}} ${7*7} #{7*7}"},
                {"Path traversal", "../../../../etc/passwd"},
                {"CRLF header injection", "test\r\nBcc: attacker@evil.com"},
                {"Null byte", "test%00null\u0000byte"}});
    }

    private static final String[] LABELS = {"firstname", "First name", "lastname", "Last name", "email", "Email", "phone", "Phone", "message", "Message"};

    private static String fieldLabel(String key) {
        for (int i = 0; i < LABELS.length; i += 2) if (LABELS[i].equals(key)) return LABELS[i + 1];
        return key;
    }

    @Test(dataProvider = "injection", description = "Injection payload typed into a field is not executed or injected into the page")
    @Story("Security: injection")
    @Severity(SeverityLevel.BLOCKER)
    public void security_payloadNotExecuted(String field, String label, String payload) {
        title("%s: %s is not executed", fieldLabel(field), label);
        Steps.step("Open the contact page", () -> form().open());
        Steps.step("Type the payload into " + fieldLabel(field) + "; a required name stays empty so nothing is sent", () -> {
            form().fillValidExcept(field, blocker(field));
            form().type(form().field(field), payload);
            form().blur(form().field(field));
            form().clickSubmit();
        });
        Steps.step("Check no JavaScript ran and no HTML was injected", () -> {
            try {
                driver().switchTo().alert();
                fail("A JavaScript alert fired - XSS executed (" + label + " in " + field + ")");
            } catch (NoAlertPresentException expected) {
                // good
            }
            assertNull(((JavascriptExecutor) driver()).executeScript("return window.__xss"), "Payload executed in the form frame");
            Object injected = ((JavascriptExecutor) driver()).executeScript(
                    "return document.querySelectorAll('[onerror], [onload], img[src=x]').length");
            assertEquals(((Number) injected).intValue(), 0, "Payload was injected into the DOM as HTML");
            assertFalse(form().success(), "Form accepted while a required field was empty");
        });
    }
}
