package com.cloudstorage.e2e;

import com.microsoft.playwright.*;
import org.junit.jupiter.api.*;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import java.util.regex.Pattern;

class CloudStorageE2ETest {

    private Playwright playwright;
    private Browser browser;
    private Page page;

    @BeforeEach
    void setUp() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions().setHeadless(true));
        page = browser.newPage();
    }

    @AfterEach
    void tearDown() {
        if (browser != null)
            browser.close();
        if (playwright != null)
            playwright.close();
    }

    @Test
    @DisplayName("E2E: Registration page loads correctly")
    void testRegistrationPage() {
        // Navigate to registration page
        page.navigate("http://localhost:8080/register");

        // Contains - check for heading
        assertThat(page.getByText("Register")).isVisible();

        // Content equals - check title
        assertThat(page).hasTitle(Pattern.compile(".*Register.*"));

        // Check that email and password fields exist
        assertThat(page.getByPlaceholder("Email")).isVisible();
        assertThat(page.getByPlaceholder("Password")).isVisible();
    }

    @Test
    @DisplayName("E2E: Login page loads correctly")
    void testLoginPage() {
        page.navigate("http://localhost:8080/login");

        // Contains - check for heading
        assertThat(page.getByText("Login")).isVisible();

        // Check that fields exist
        assertThat(page.getByPlaceholder("Email")).isVisible();
        assertThat(page.getByPlaceholder("Password")).isVisible();
    }

    @Test
    @DisplayName("E2E: Dashboard loads with quota information")
    void testDashboard() {
        page.navigate("http://localhost:8080/dashboard");

        // Content equals - check quota
        assertThat(page.getByTestId("quota")).hasText("Quota: 50 MB");

        // Contains - check for welcome message
        assertThat(page.getByText("Dashboard")).isVisible();

        // Check quota bar exists
        assertThat(page.getByTestId("quota-bar")).isVisible();
    }
}