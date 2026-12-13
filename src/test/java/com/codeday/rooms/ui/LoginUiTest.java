package com.codeday.rooms.ui;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Logging in and out of the Hebrew UI with an ID number and email. */
class LoginUiTest extends UiTestBase {

	@Test
	void thePageIsHebrewRightToLeft() {
		open();

		assertThat(page.locator("html")).hasAttribute("lang", "he");
		assertThat(page.locator("html")).hasAttribute("dir", "rtl");
		assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("חדרי לימוד"))).isVisible();
	}

	@Test
	void aStudentLogsInAndIsGreetedByName() {
		logIn(DANA_ID, DANA_EMAIL);

		assertThat(page.getByText("שלום, Dana Levi")).isVisible();
		assertThat(page.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName("רשימת המתנה"))).isVisible();
	}

	@Test
	void anAdministratorDoesNotSeeTheWaitlistTab() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		assertThat(page.getByText("שלום, Rina Katz")).isVisible();
		assertThat(page.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName("התראות"))).isVisible();
		assertThat(page.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName("רשימת המתנה"))).hasCount(0);
	}

	@Test
	void detailsThatDoNotMatchAUserShowAHebrewError() {
		open();
		page.getByLabel("תעודת זהות").fill(DANA_ID);
		page.getByLabel("אימייל").fill(ADMIN_EMAIL);
		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("כניסה")).click();

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("תעודת הזהות והאימייל לא תואמים למשתמש רשום");
		assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("יציאה"))).hasCount(0);
	}

	@Test
	void loggingOutReturnsToTheLoginForm() {
		logIn(DANA_ID, DANA_EMAIL);

		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("יציאה")).click();

		assertThat(page.getByLabel("תעודת זהות")).isVisible();
		assertThat(page.getByText("שלום, Dana Levi")).hasCount(0);
	}

	@Test
	void aReloadKeepsTheUserLoggedIn() {
		logIn(DANA_ID, DANA_EMAIL);

		page.reload();

		assertThat(page.getByText("שלום, Dana Levi")).isVisible();
	}
}
