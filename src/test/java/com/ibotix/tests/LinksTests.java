package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Config;
import com.ibotix.utils.Steps;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.testng.annotations.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

import static org.testng.Assert.assertTrue;

/**
 * Link health checks: internal links must return HTTP 200, external links must be reachable,
 * and links opening in a new tab must be safe.
 *
 * Links are collected with Selenium (so JavaScript-rendered links are included) and then checked
 * over plain HTTP, which is much faster than opening each target in the browser.
 */
@Epic("IBOTIX.AI website")
@Feature("Links")
public class LinksTests extends BaseTest {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            // Force HTTP/1.1 to avoid HTTP/2 stream and connection-reset problems seen with some servers
            .version(HttpClient.Version.HTTP_1_1)
            // Follow redirects so the final status code is evaluated, not the 301/302 itself
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    // Returns the HTTP status of a GET request to the URL, or -1 if it cannot be reached.
    // The body is discarded because only the status code matters.
    private static int status(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    // Some servers reject requests that have no User-Agent
                    .header("User-Agent", "Mozilla/5.0 (QA automation)")
                    .GET().build();
            return HTTP.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (Exception e) {
            // Retry once with a longer timeout; a second failure is attached to the Allure report
            // one retry: a single network hiccup must not fail the test
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                        .header("User-Agent", "Mozilla/5.0 (QA automation)").GET().build();
                return HTTP.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
            } catch (Exception e2) {
                Allure.addAttachment("Request error " + url, e2.toString());
                return -1;
            }
        }
    }

    // Opens a page and returns its absolute http(s) links, without fragments, sorted and de-duplicated.
    private Set<String> collectLinks(String path) {
        open(path);
        Set<String> out = new TreeSet<>();
        for (WebElement a : driver().findElements(By.cssSelector("a[href]"))) {
            String href = a.getAttribute("href");
            // Skips mailto:, tel: and javascript: links; strips #anchors so one page is checked once
            if (href != null && href.startsWith("http")) out.add(href.split("#")[0]);
        }
        return out;
    }

    // Checks for broken internal links across all pages in Config.PAGES. Dead links hurt UX and SEO.
    // Expected: every link under the base URL returns exactly 200 (the list is attached to the report).
    @Test(description = "Every internal link on every page returns HTTP 200")
    @Severity(SeverityLevel.CRITICAL)
    public void internalLinksAreNotBroken() {
        Set<String> all = new TreeSet<>();
        Steps.step("Collect links from all pages", () -> {
            for (String p : Config.PAGES) all.addAll(collectLinks(p));
        });
        List<String> broken = new ArrayList<>();
        Steps.step("Check internal links over HTTP", () -> {
            for (String link : all) {
                if (!link.startsWith(Config.BASE_URL)) continue;
                int s = status(link);
                if (s != 200) broken.add(s + "  " + link);
            }
        });
        Allure.addAttachment("Checked internal links", String.join("\n", all.stream()
                .filter(l -> l.startsWith(Config.BASE_URL)).toList()));
        assertTrue(broken.isEmpty(), "Broken internal links:\n" + String.join("\n", broken));
    }

    // Checks outbound links on the main pages. Social sites often block automated clients,
    // so those codes are not treated as failures. Expected: each link returns 2xx/3xx or a bot-block code.
    @Test(description = "External links (social, partner sites) respond; bot-blocking codes are tolerated")
    @Severity(SeverityLevel.NORMAL)
    public void externalLinksAreReachable() {
        Set<String> external = new TreeSet<>();
        Steps.step("Collect external links", () -> {
            for (String p : List.of("/", "/company/contact-us", "/company/about-us")) {
                for (String l : collectLinks(p)) if (!l.startsWith(Config.BASE_URL)) external.add(l);
            }
        });
        List<String> broken = new ArrayList<>();
        Steps.step("Check external links over HTTP", () -> {
            for (String link : external) {
                int s = status(link);
                // 401/403/429/999 = site refuses automated clients (LinkedIn, Facebook, Instagram) - not broken
                boolean ok = (s >= 200 && s < 400) || s == 401 || s == 403 || s == 429 || s == 999;
                if (!ok) broken.add(s + "  " + link);
            }
        });
        Allure.addAttachment("Checked external links", String.join("\n", external));
        assertTrue(broken.isEmpty(), "Unreachable external links:\n" + String.join("\n", broken));
    }

    // Checks a security best practice: pages opened in a new tab must not get access to window.opener.
    // Expected: every target=_blank link on the home page has rel containing "noopener".
    @Test(description = "External links open safely (rel=noopener when target=_blank)")
    @Severity(SeverityLevel.MINOR)
    public void externalLinksUseNoopener() {
        List<String> bad = new ArrayList<>();
        Steps.step("Inspect target=_blank links", () -> {
            open("/");
            for (WebElement a : driver().findElements(By.cssSelector("a[target='_blank']"))) {
                String rel = a.getAttribute("rel");
                if (rel == null || !rel.contains("noopener")) bad.add(a.getAttribute("href"));
            }
        });
        assertTrue(bad.isEmpty(), "Links missing rel=noopener: " + bad);
    }
}
