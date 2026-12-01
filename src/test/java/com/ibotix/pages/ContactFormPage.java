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

    public static final String PATH = "/company/contact-us";
    private static final String FRAME = "iframe[src*='hsforms']";

    private final WebDriver driver;
    private final WebDriverWait wait;

    public ContactFormPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    // ---------- navigation ----------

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

    public void leave() {
        try {
            driver.switchTo().defaultContent();
        } catch (Exception ignored) {
        }
    }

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

    private WebElement find(String css) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
    }

    public List<WebElement> visibleInputs() {
        return driver.findElements(By.cssSelector(
                "input:not([type=hidden]):not([type=submit]):not([type=checkbox]), textarea")).stream()
                .filter(WebElement::isDisplayed).toList();
    }

    // ---------- actions ----------

    /** Types (or pastes via JS for long / non-BMP text such as emoji) and fires input events. */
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

    public String value(WebElement el) {
        String v = el.getAttribute("value");
        return v == null ? "" : v;
    }

    public void blur(WebElement el) {
        el.sendKeys(Keys.TAB);
    }

    /** Fill every field with valid test data, except the ones named in {@code skip}. */
    public void fillValidExcept(String... skip) {
        java.util.Set<String> s = java.util.Set.of(skip);
        if (!s.contains("firstname")) type(firstName(), "QA");
        if (!s.contains("lastname")) type(lastName(), "Automation");
        if (!s.contains("email")) type(email(), "qa.automation@example.com");
        if (!s.contains("phone")) type(phone(), "9999999999");
        if (!s.contains("message")) type(message(), "Automated QA test - please ignore.");
    }

    /** Safe submit: blocked by the required First/Last name fields, so nothing is sent. */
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
    public void clickSubmitForReal() {
        WebElement b = driver.findElement(By.cssSelector("input[type='submit'], button[type='submit']"));
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].scrollIntoView({block:'center'})", b);
        js.executeScript("arguments[0].click()", b); // JS click: the floating chatbot button can cover the real one
    }

    // ---------- state ----------

    /** Visible validation / error message texts. */
    @SuppressWarnings("unchecked")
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

    public boolean hasErrors() { return !errors().isEmpty(); }

    public boolean success() {
        String t = driver.findElement(By.tagName("body")).getText().toLowerCase();
        return t.contains("thank you") || t.contains("thanks for") || t.contains("we'll be in touch")
                || t.contains("submitted successfully");
    }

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
