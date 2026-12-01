package com.ibotix.tests;

import com.ibotix.base.BaseTest;
import com.ibotix.utils.Config;
import io.qameta.allure.*;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.testng.Assert.assertTrue;

@Epic("IBOTIX.AI website")
@Feature("Security headers")
public class SecurityTests extends BaseTest {

    @DataProvider(name = "headers")
    public Object[][] headers() {
        String[][] h = {
                {"Strict-Transport-Security", "forces HTTPS (HSTS)"},
                {"X-Content-Type-Options", "stops MIME sniffing"},
                {"Referrer-Policy", "limits referrer leakage"},
                {"Content-Security-Policy", "limits scripts, frames and XSS"},
                {"X-Frame-Options", "prevents clickjacking (or CSP frame-ancestors)"}};
        String[] pages = {"/", "/company/contact-us"};
        Object[][] rows = new Object[h.length * pages.length][];
        int i = 0;
        for (String p : pages) for (String[] x : h) rows[i++] = new Object[]{p, x[0], x[1]};
        return rows;
    }

    @Test(dataProvider = "headers", description = "Response sends a security header")
    @Story("HTTP response headers")
    @Severity(SeverityLevel.NORMAL)
    public void securityHeaderPresent(String path, String header, String purpose) throws Exception {
        title("%s sends %s (%s)", path, header, purpose);
        HttpResponse<Void> r = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(Config.BASE_URL + path)).GET().build(),
                HttpResponse.BodyHandlers.discarding());
        StringBuilder sb = new StringBuilder();
        r.headers().map().forEach((k, v) -> sb.append(k).append(": ").append(v).append('\n'));
        Allure.addAttachment("All response headers", sb.toString());
        boolean present = r.headers().firstValue(header).isPresent();
        if (!present && header.equals("X-Frame-Options")) {
            present = r.headers().firstValue("Content-Security-Policy").map(v -> v.contains("frame-ancestors")).orElse(false);
        }
        assertTrue(present, "Missing header " + header + " on " + path + " - it " + purpose);
    }
}
