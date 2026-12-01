# IBOTIX.AI - Selenium + TestNG + Allure automation

Java 17, Selenium 4.25, TestNG 7, Allure 2.29. Tests run **4 in parallel** (each test gets its own Chrome).

## Run locally

```bash
brew install openjdk@17
export JAVA_HOME=/opt/homebrew/opt/openjdk@17 PATH=/opt/homebrew/opt/openjdk@17/bin:$PATH

mvn clean test                       # visible Chrome
mvn clean test -Dheadless=true       # no browser window
mvn allure:serve                     # open the Allure report (screenshots on every step)
```

Only the contact form tests: `mvn clean test -Dsuite=src/test/resources/testng-contact-form.xml`

Other site: `-DbaseUrl=https://staging.example.com`. Change parallelism in `src/test/resources/testng.xml` (`thread-count`).

## What is covered

| Class | Cases |
|---|---|
| `HomePageTests` | title, H1, header, CTAs, footer, logo |
| `NavigationTests` | menus, menu links, all 23 pages load, 404 page |
| `LinksTests` | internal/external link health, `rel=noopener` |
| `SeoAndQualityTests` | title/description, one H1, meta tags, image alt, console errors, robots, sitemap, HTTPS, load time |
| `SecurityTests` | HSTS, CSP, X-Frame-Options, X-Content-Type-Options, Referrer-Policy |
| `ResponsiveTests` | no sideways scroll on 7 pages x 4 screen sizes, mobile menu |
| `ContactAndChatbotTests` | office addresses, chatbot open/close |
| `ContactFormTests` | form UI, empty/whitespace submit, layout, security |
| `ContactFormFieldTests` | per field (first name, last name, email, phone, message): valid, invalid, edge, required, 10 injection payloads |

## Contact form safety

The contact form is the **live production** form (HubSpot). By default nothing is ever sent:

* tests either type without submitting, or click Submit while a required name field is empty;
* `ContactFormPage.clickSubmit()` throws if both required name fields are filled;
* the 2 tests that really submit are **skipped** unless you pass `-DallowSubmit=true`.

## GitHub Actions

`.github/workflows/qa.yml` runs on push, pull request, manually and daily:
runs the tests -> builds the Allure report -> publishes it to **GitHub Pages** -> **emails** a summary with the report link and the zipped report.

One-time setup:

1. Repo **Settings -> Pages -> Source: GitHub Actions**.
2. Repo **Settings -> Secrets and variables -> Actions** needs: `GMAIL_FROM`, `GMAIL_TO`, `GMAIL_APP_PASSWORD`
   (a Google *app password*, not the normal Gmail password).
3. Push to `main`.
