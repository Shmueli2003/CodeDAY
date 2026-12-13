package com.codeday.rooms.ui;

import com.codeday.rooms.storage.DataResetService;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.microsoft.playwright.assertions.PlaywrightAssertions;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * End-to-end tests through the Hebrew web UI in a headless Chromium. The app
 * runs on a random port with its own data folder and the clock frozen at
 * 2026-12-14 08:00; every test starts from the seed data and a fresh browser
 * context (so nobody is logged in).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "app.data-dir=target/test-data/ui", "app.fixed-time=2026-12-14T08:00" })
abstract class UiTestBase {

	static final String DANA_ID = "111111118";
	static final String DANA_EMAIL = "dana.levi@campus.ac.il";
	static final String ADMIN_ID = "333333334";
	static final String ADMIN_EMAIL = "admin@campus.ac.il";

	private static Playwright playwright;
	private static Browser browser;

	@LocalServerPort
	int port;

	@Autowired
	DataResetService reset;

	BrowserContext context;
	Page page;

	@BeforeAll
	static void startBrowser() {
		playwright = Playwright.create();
		browser = playwright.chromium().launch();
		// The app is local, so 5 seconds is plenty; a failing test fails fast.
		PlaywrightAssertions.setDefaultAssertionTimeout(5_000);
	}

	@AfterAll
	static void stopBrowser() {
		playwright.close();
	}

	@BeforeEach
	void openTheApp() {
		reset.reset();
		context = browser.newContext();
		context.setDefaultTimeout(5_000);
		page = context.newPage();
	}

	@AfterEach
	void closeTheBrowserContext() {
		context.close();
	}

	void open() {
		page.navigate("http://localhost:" + port + "/");
	}

	void logIn(String idNumber, String email) {
		open();
		page.getByLabel("תעודת זהות").fill(idNumber);
		page.getByLabel("אימייל").fill(email);
		page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
				new Page.GetByRoleOptions().setName("כניסה")).click();
		assertThat(page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
				new Page.GetByRoleOptions().setName("יציאה"))).isVisible();
	}

	void openTab(String name) {
		page.getByRole(com.microsoft.playwright.options.AriaRole.TAB, new Page.GetByRoleOptions().setName(name)).click();
	}
}
