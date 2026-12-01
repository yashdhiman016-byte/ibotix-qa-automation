package com.ibotix.utils;

import java.util.List;

/** Central place for run settings. Values come from -D system properties (e.g. -Dheadless=true) with safe defaults. */
public final class Config {
    private Config() {}

    // Reads a system property; falls back to the default when missing/blank/unresolved Maven placeholder like ${x}.
    private static String prop(String key, String def) {
        String v = System.getProperty(key);
        return (v == null || v.isBlank() || v.startsWith("${")) ? def : v;
    }

    public static final String BASE_URL = prop("baseUrl", "https://ibotix.ai").replaceAll("/+$", "");
    public static final boolean HEADLESS = Boolean.parseBoolean(prop("headless", "false"));

    /**
     * Tests that really SUBMIT the production contact form (creates a lead / sends mail to the sales team).
     * Off by default. Enable with: mvn test -DallowSubmit=true
     */
    public static final boolean ALLOW_SUBMIT = Boolean.parseBoolean(prop("allowSubmit", "false"));

    /** Every internal page discovered on the site. */
    public static final List<String> PAGES = List.of(
            "/",
            "/product/the-doc-forensics",
            "/product/ibotix-hire",
            "/product/campaign-generator",
            "/product/contact-center-ai",
            "/product/ai-cctv-software",
            "/use-case/healthcare-hospitals",
            "/use-case/banking",
            "/use-case/edtech",
            "/use-case/hospitality",
            "/use-case/retail-ecommerce",
            "/use-case/manufacturing",
            "/solution/ai-hiring-and-staffing",
            "/solution/intelligent-automation",
            "/solution/ai-gen-ai-solutions",
            "/company/about-us",
            "/company/contact-us",
            "/company/pricing",
            "/company/blogs",
            "/company/current-openings",
            "/company/life-at-ibotix",
            "/privacy-policy",
            "/terms-of-service");

    /** Top-nav menu name -> href prefix of the links its dropdown must show. */
    public static final String[][] NAV_MENUS = {
            {"Products", "/product/"},
            {"Use Case", "/use-case/"},
            {"Solutions", "/solution/"},
            {"Company", "/company/"}};
}
