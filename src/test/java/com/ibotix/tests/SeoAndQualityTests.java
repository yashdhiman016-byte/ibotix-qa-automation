package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Config;
import com.ibotix.utils.Steps;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.Story;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.logging.LogType;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.*;

@Epic("IBOTIX.AI website")
@Feature("SEO & page quality")
public class SeoAndQualityTests extends BaseTest {

    @DataProvider(name = "pages")
    public Object[][] pages() {
        return Config.PAGES.stream().map(p -> new Object[]{p}).toArray(Object[][]::new);
    }

    private String meta(String selector) {
        List<WebElement> el = driver().findElements(By.cssSelector(selector));
        return el.isEmpty() ? null : el.get(0).getAttribute("content");
    }

    @Test(dataProvider = "pages", description = "Page has a title of 10-70 characters and a meta description")
    @Story("Titles & descriptions")
    @Severity(SeverityLevel.MINOR)
    public void titleAndDescription(String path) {
        title("Title and description OK on %s", path);
        Steps.step("Open " + path, () -> open(path));
        Steps.step("Verify title and description", () -> {
            String t = driver().getTitle();
            assertTrue(t.length() >= 10 && t.length() <= 70, "Title length " + t.length() + ": " + t);
            String d = meta("meta[name='description']");
            assertTrue(d != null && d.length() > 30, "Meta description missing/too short on " + path);
        });
    }

    @Test(dataProvider = "pages", description = "Page has exactly one H1 heading")
    @Story("Headings")
    @Severity(SeverityLevel.NORMAL)
    public void singleH1(String path) {
        title("Exactly one H1 on %s", path);
        Steps.step("Open " + path, () -> open(path));
        Steps.step("Verify one H1", () ->
                assertEquals(driver().findElements(By.tagName("h1")).size(), 1, "h1 count on " + path));
    }

    @Test(dataProvider = "pages", description = "Page has canonical, Open Graph tags, lang and viewport")
    @Story("Meta tags")
    @Severity(SeverityLevel.MINOR)
    public void metaTags(String path) {
        title("Canonical, Open Graph, lang and viewport tags on %s", path);
        Steps.step("Open " + path, () -> open(path));
        Steps.step("Verify meta tags", () -> {
            assertFalse(driver().findElements(By.cssSelector("link[rel='canonical']")).isEmpty(), "canonical missing");
            assertNotNull(meta("meta[property='og:title']"), "og:title missing");
            assertNotNull(meta("meta[property='og:description']"), "og:description missing");
            assertNotNull(meta("meta[name='viewport']"), "viewport missing");
            String lang = driver().findElement(By.tagName("html")).getAttribute("lang");
            assertTrue(lang != null && !lang.isBlank(), "html lang missing");
        });
    }

    @Test(dataProvider = "pages", description = "All images have an alt attribute (use alt=\"\" for decorative images)")
    @Story("Accessibility")
    @Severity(SeverityLevel.MINOR)
    public void imagesHaveAlt(String path) {
        title("All images have an alt attribute on %s", path);
        Steps.step("Open " + path + " and scroll to load lazy images", () -> {
            open(path);
            js("window.scrollTo(0, document.body.scrollHeight)");
        });
        Steps.step("Verify alt attributes", () -> {
            List<String> missing = new ArrayList<>();
            for (WebElement img : driver().findElements(By.tagName("img"))) {
                if (img.getAttribute("alt") == null || img.getDomAttribute("alt") == null) {
                    missing.add(img.getAttribute("src"));
                }
            }
            if (!missing.isEmpty()) Allure.addAttachment("Images without alt", String.join("\n", missing));
            assertTrue(missing.isEmpty(), missing.size() + " image(s) without alt attribute on " + path);
        });
    }

    @Test(dataProvider = "pages", description = "Page has no severe browser console errors")
    @Story("Console errors")
    @Severity(SeverityLevel.NORMAL)
    public void noConsoleErrors(String path) {
        title("No console errors on %s", path);
        List<String> errors = new ArrayList<>();
        Steps.step("Open " + path, () -> open(path));
        Steps.step("Read browser console", () -> {
            for (LogEntry e : driver().manage().logs().get(LogType.BROWSER)) {
                if ("SEVERE".equals(e.getLevel().getName())) errors.add(e.getMessage());
            }
            if (!errors.isEmpty()) Allure.addAttachment("Console errors", String.join("\n\n", errors));
        });
        assertTrue(errors.isEmpty(), errors.size() + " console error(s) on " + path + ": " + errors);
    }

    @Test(description = "robots.txt is served")
    @Severity(SeverityLevel.MINOR)
    public void robotsTxt() {
        Steps.step("Open robots.txt", () -> open("/robots.txt"));
        Steps.step("Verify content", () -> {
            String body = driver().findElement(By.tagName("body")).getText().toLowerCase();
            assertTrue(body.contains("user-agent"), "robots.txt has no User-agent directive");
        });
    }

    @Test(description = "sitemap.xml is served and lists URLs")
    @Severity(SeverityLevel.MINOR)
    public void sitemapXml() {
        Steps.step("Open sitemap.xml", () -> open("/sitemap.xml"));
        Steps.step("Verify content", () -> {
            String src = driver().getPageSource();
            assertTrue(src.contains("<loc>") || src.contains("urlset"), "sitemap.xml has no <loc> entries");
        });
    }

    @Test(description = "HTTP redirects to HTTPS")
    @Severity(SeverityLevel.CRITICAL)
    public void httpRedirectsToHttps() throws Exception {
        String httpUrl = Config.BASE_URL.replaceFirst("^https://", "http://");
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();
        HttpResponse<Void> r = client.send(HttpRequest.newBuilder(URI.create(httpUrl)).GET().build(),
                HttpResponse.BodyHandlers.discarding());
        Allure.addAttachment("Final URL", r.uri().toString());
        assertEquals(r.uri().getScheme(), "https", "Did not end up on HTTPS: " + r.uri());
    }

    @Test(description = "Home page fully loads within 8 seconds")
    @Severity(SeverityLevel.NORMAL)
    public void homePageLoadTime() {
        long[] ms = new long[1];
        Steps.step("Load home page and measure", () -> {
            long t = System.currentTimeMillis();
            open("/");
            ms[0] = System.currentTimeMillis() - t;
        });
        Allure.addAttachment("Load time (ms)", String.valueOf(ms[0]));
        assertTrue(ms[0] < 8000, "Home page took " + ms[0] + " ms");
    }
}
