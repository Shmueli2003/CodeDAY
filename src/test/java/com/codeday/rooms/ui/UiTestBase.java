package com.codeday.rooms.ui;

import java.util.ArrayList;
import java.util.List;

import com.codeday.rooms.storage.DataResetService;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * End-to-end tests through the Hebrew web UI in a headless Chromium. The app
 * runs on a random port with its own data folder and the clock frozen at
 * 2026-12-14 08:00 in Israel. The browser's clock stands at the same time, so
 * the checks in the forms agree with the server. Every test starts from the
 * seed data (what {@code POST /api/test/reset} does) and a fresh browser
 * context, so nobody is logged in.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "app.data-dir=target/test-data/ui", "app.fixed-time=2026-12-14T08:00" })
abstract class UiTestBase {

	static final String DANA_ID = "111111118";
	static final String DANA_EMAIL = "dana.levi@campus.ac.il";
	static final String YOSSI_ID = "222222226";
	static final String YOSSI_EMAIL = "yossi.cohen@campus.ac.il";
	static final String ADMIN_ID = "333333334";
	static final String ADMIN_EMAIL = "admin@campus.ac.il";

	/** 2026-12-14 08:00 in Israel, the server's frozen time. */
	static final String NOW = "2026-12-14T06:00:00Z";

	private static Playwright playwright;
	private static Browser browser;

	@LocalServerPort
	int port;

	@Autowired
	DataResetService reset;

	private final List<BrowserContext> contexts = new ArrayList<>();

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
		page = newBrowserPage();
	}

	@AfterEach
	void closeTheBrowsers() {
		contexts.forEach(BrowserContext::close);
		contexts.clear();
	}

	/** A page in a browser of its own, as another person on another computer would have. */
	Page newBrowserPage() {
		BrowserContext context = browser.newContext();
		context.setDefaultTimeout(5_000);
		contexts.add(context);
		Page newPage = context.newPage();
		newPage.clock().setFixedTime(NOW);
		return newPage;
	}

	void open() {
		page.navigate("http://localhost:" + port + "/");
	}

	void logIn(String idNumber, String email) {
		logIn(page, idNumber, email);
	}

	void logIn(Page on, String idNumber, String email) {
		on.navigate("http://localhost:" + port + "/");
		on.getByLabel("תעודת זהות").fill(idNumber);
		on.getByLabel("אימייל").fill(email);
		on.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("כניסה")).click();
		assertThat(on.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("יציאה"))).isVisible();
	}

	void openTab(String name) {
		openTab(page, name);
	}

	static void openTab(Page on, String name) {
		tab(on, name).click();
	}

	Locator tab(String name) {
		return tab(page, name);
	}

	static Locator tab(Page on, String name) {
		return on.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName(name));
	}

	/** The open tab panel with this name; several panels have fields with the same label. */
	Locator panel(String name) {
		return panel(page, name);
	}

	static Locator panel(Page on, String name) {
		return on.getByRole(AriaRole.TABPANEL, new Page.GetByRoleOptions().setName(name));
	}

	static Locator button(Locator within, String name) {
		return within.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name));
	}

	static Locator field(Locator within, String label) {
		return within.getByLabel(label, new Locator.GetByLabelOptions().setExact(true));
	}
}
