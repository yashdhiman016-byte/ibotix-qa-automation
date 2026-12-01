package com.ibotix.pages;

import com.ibotix.utils.Config;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.util.List;

/**
 * Page object for the HubSpot contact form (inside an iframe) on /company/contact-us.
 *
 * SAFETY GUARD: {@link #clickSubmit()} refuses to click Submit unless First name or Last name is empty
 * (both are required, so the form's own validation blocks the request and nothing reaches production).
 * Only {@link #clickSubmitForReal()} sends data, and tests call it only when -DallowSubmit=true.
 */
public class ContactFormPage {

    // Page Object Model: all locators and form actions live here, so tests stay short and a UI change is fixed in one place.
    public static final String PATH = "/company/contact-us";
    // The form is a HubSpot embed, i.e. inside an <iframe>; Selenium must switch into it before touching any field.
    private static final String FRAME = "iframe[src*='hsforms']";

    private final WebDriver driver;
    private final WebDriverWait wait;

    public ContactFormPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    // ---------- navigation ----------

    // Opens the contact page and switches into the form iframe.
    public ContactFormPage open() {
        driver.get(Config.BASE_URL + PATH);
        switchToForm();
        return this;
    }

    /** Wait for the HubSpot iframe, switch into it and wait for the fields. */
    public ContactFormPage switchToForm() {
        driver.switchTo().defaultContent();
        wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(FRAME)));
        driver.switchTo().frame(driver.findElement(By.cssSelector(FRAME)));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[type='email'], input[name*='email']")));
        return this;
    }

    // Back to the main page (needed to interact with things outside the iframe, e.g. scrolling or the chatbot).
    public void leave() {
        try {
            driver.switchTo().defaultContent();
        } catch (Exception ignored) {
        }
    }

    // The iframe element itself (used to check its size/position, e.g. mobile overflow).
    public WebElement iframe() {
        driver.switchTo().defaultContent();
        wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(FRAME)));
        return driver.findElement(By.cssSelector(FRAME));
    }

    // ---------- fields ----------

    public WebElement firstName() { return find("input[name$='/firstname'], input[name*='firstname']"); }
    public WebElement lastName()  { return find("input[name$='/lastname'], input[name*='lastname']"); }
    public WebElement email()     { return find("input[type='email'], input[name*='email']"); }
    public WebElement phone()     { return find("input[type='tel']"); }
    public WebElement message()   { return find("textarea"); }

    // Looks a field up by a short key (firstname, lastname, email, phone, message); lets data-driven tests pick fields by name.
    public WebElement field(String key) {
        return switch (key) {
            case "firstname" -> firstName();
            case "lastname" -> lastName();
            case "email" -> email();
            case "phone" -> phone();
            case "message" -> message();
            default -> throw new IllegalArgumentException("Unknown field " + key);
        };
    }

    // Waits until the element is present inside the frame, then returns it.
    private WebElement find(String css) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
    }

    // All visible inputs/textarea: used to verify the expected set of fields is rendered.
    public List<WebElement> visibleInputs() {
        return driver.findElements(By.cssSelector(
                "input:not([type=hidden]):not([type=submit]):not([type=checkbox]), textarea")).stream()
                .filter(WebElement::isDisplayed).toList();
    }

    // ---------- actions ----------

    /** Types (or pastes via JS for long / non-BMP text such as emoji) and fires input events. */
    // Types text. Normal sendKeys for ordinary text; a JS value-setter for empty, very long, emoji or control-character
    // input, because sendKeys is slow/unreliable for those (e.g. a TAB character would move focus to the next field).
    public void type(WebElement el, String text) {
        boolean needsJs = text.isEmpty() || text.length() > 300
                || text.codePoints().anyMatch(cp -> cp > 0xFFFF || (cp < 32 && cp != 10)); // emoji, tab etc. would move focus / fail in sendKeys
        if (needsJs) {
            ((JavascriptExecutor) driver).executeScript(
                    "const el=arguments[0], v=arguments[1];"
                            + "const proto = el.tagName==='TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;"
                            + "Object.getOwnPropertyDescriptor(proto,'value').set.call(el,v);"
                            + "el.dispatchEvent(new Event('input',{bubbles:true}));"
                            + "el.dispatchEvent(new Event('change',{bubbles:true}));", el, text);
        } else {
            el.clear();
            if (!text.isEmpty()) el.sendKeys(text);
        }
    }

    public void type(String fieldKey, String text) { type(field(fieldKey), text); }

    // Current value of an input (to assert what the field really accepted or trimmed).
    public String value(WebElement el) {
        String v = el.getAttribute("value");
        return v == null ? "" : v;
    }

    // Moves focus away from a field (Tab) so the form runs its on-blur validation.
    public void blur(WebElement el) {
        el.sendKeys(Keys.TAB);
    }

    /** Fill every field with valid test data, except the ones named in {@code skip}. */
    // Fills every field with valid data except the named ones; lets a test isolate ONE field under test.
    public void fillValidExcept(String... skip) {
        java.util.Set<String> s = java.util.Set.of(skip);
        if (!s.contains("firstname")) type(firstName(), "QA");
        if (!s.contains("lastname")) type(lastName(), "Automation");
        if (!s.contains("email")) type(email(), "qa.automation@example.com");
        if (!s.contains("phone")) type(phone(), "9999999999");
        if (!s.contains("message")) type(message(), "Automated QA test - please ignore.");
    }

    /** Safe submit: blocked by the required First/Last name fields, so nothing is sent. */
    // SAFE submit: throws unless First or Last name is empty, so the form's own validation blocks it and no lead is created.
    // Uses a JS click because the floating chatbot can cover the real button.
    public void clickSubmit() {
        boolean blocked = value(firstName()).isBlank() || value(lastName()).isBlank();
        if (!blocked) {
            throw new IllegalStateException("SAFETY GUARD: refusing to click Submit with both required name fields "
                    + "filled - this would send a real lead to production. Leave First or Last name empty, "
                    + "or use clickSubmitForReal() together with -DallowSubmit=true.");
        }
        clickSubmitForReal();
    }

    /** Sends the form for real. Only call from tests guarded by Config.ALLOW_SUBMIT. */
    // Really submits to production. Only used by tests gated behind -DallowSubmit=true.
    public void clickSubmitForReal() {
        WebElement b = driver.findElement(By.cssSelector("input[type='submit'], button[type='submit']"));
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].scrollIntoView({block:'center'})", b);
        js.executeScript("arguments[0].click()", b); // JS click: the floating chatbot button can cover the real one
    }

    // ---------- state ----------

    /** Visible validation / error message texts. */
    @SuppressWarnings("unchecked")
    // Collects the visible validation messages shown by the form.
    public List<String> errors() {
        Object r = ((JavascriptExecutor) driver).executeScript(
                "const vis = e => e.offsetParent !== null && e.getBoundingClientRect().height > 0;"
                        + "const out = new Set();"
                        + "document.querySelectorAll(\"[class*='rror' i], [role='alert'], .hs-error-msg\").forEach(e => {"
                        + "  const t = (e.innerText||'').trim();"
                        + "  if (t && t.length < 200 && vis(e)) out.add(t);"
                        + "});"
                        + "return [...out];");
        return (List<String>) r;
    }

    // Convenience: true if any validation message is visible.
    public boolean hasErrors() { return !errors().isEmpty(); }

    // True when the form shows its thank-you / success state.
    public boolean success() {
        String t = driver.findElement(By.tagName("body")).getText().toLowerCase();
        return t.contains("thank you") || t.contains("thanks for") || t.contains("we'll be in touch")
                || t.contains("submitted successfully");
    }

    // Text dump of the form's inputs, attached to the report for debugging.
    public String inventory() {
        StringBuilder sb = new StringBuilder();
        for (WebElement f : driver.findElements(By.cssSelector("input, textarea, select"))) {
            sb.append(f.getTagName()).append(" type=").append(f.getAttribute("type"))
                    .append(" name=").append(f.getAttribute("name"))
                    .append(" required=").append(f.getAttribute("required"))
                    .append(" maxlength=").append(f.getAttribute("maxlength"))
                    .append(" autocomplete=").append(f.getAttribute("autocomplete"))
                    .append(" displayed=").append(f.isDisplayed()).append('\n');
        }
        return sb.toString();
    }
}
