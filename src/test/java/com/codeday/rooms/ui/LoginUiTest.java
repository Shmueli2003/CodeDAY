package com.codeday.rooms.ui;

import java.util.List;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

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
		page.reload();
		assertThat(page.getByLabel("תעודת זהות")).isVisible();
	}

	@Test
	void afterLoginTheFocusIsOnTheFirstTab() {
		logIn(DANA_ID, DANA_EMAIL);

		assertThat(tab("חיפוש חדר")).isFocused();
	}

	@Test
	void theArrowKeysMoveBetweenTabsRightToLeft() {
		logIn(DANA_ID, DANA_EMAIL);
		tab("חיפוש חדר").focus();

		page.keyboard().press("ArrowLeft");
		assertThat(tab("השריונים שלי")).isFocused();
		assertThat(tab("השריונים שלי")).hasAttribute("aria-selected", "true");

		page.keyboard().press("End");
		assertThat(tab("התראות")).isFocused();
		page.keyboard().press("ArrowRight");
		assertThat(tab("רשימת המתנה")).hasAttribute("aria-selected", "true");
		page.keyboard().press("Home");
		assertThat(tab("חיפוש חדר")).hasAttribute("aria-selected", "true");
	}

	@Test
	void onAPhoneEveryTabFitsOnTheScreen() {
		page.setViewportSize(375, 812);
		logIn(DANA_ID, DANA_EMAIL);

		for (String name : List.of("חיפוש חדר", "השריונים שלי", "רשימת המתנה", "התראות")) {
			BoundingBox box = tab(name).boundingBox();
			assertThat(box.x).as(name).isGreaterThanOrEqualTo(0);
			assertThat(box.x + box.width).as(name).isLessThanOrEqualTo(375);
		}
	}

	@Test
	void aUserThatIsNoLongerValidIsSentBackToLogin() {
		open();
		page.evaluate("() => sessionStorage.setItem('codeday.user', JSON.stringify({idNumber: '999999998', "
				+ "email: 'gone@campus.ac.il', firstName: 'Gone', lastName: 'User', role: 'STUDENT'}))");

		// The page asks the server for the notifications as soon as it loads.
		page.reload();

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("צריך להתחבר שוב");
		assertThat(page.getByLabel("תעודת זהות")).isVisible();
	}

	@Test
	void theNextUserStartsWithEmptyForms() {
		logIn(DANA_ID, DANA_EMAIL);
		field(panel("חיפוש חדר"), "משתתפים").fill("4");
		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("יציאה")).click();

		page.getByLabel("תעודת זהות").fill(YOSSI_ID);
		page.getByLabel("אימייל").fill(YOSSI_EMAIL);
		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("כניסה")).click();

		assertThat(page.getByText("שלום, Yossi Cohen")).isVisible();
		assertThat(field(panel("חיפוש חדר"), "משתתפים")).hasValue("");
	}

	@Test
	void aReloadKeepsTheUserLoggedIn() {
		logIn(DANA_ID, DANA_EMAIL);

		page.reload();

		assertThat(page.getByText("שלום, Dana Levi")).isVisible();
	}
}
