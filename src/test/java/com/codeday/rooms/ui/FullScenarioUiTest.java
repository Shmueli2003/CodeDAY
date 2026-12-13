package com.codeday.rooms.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Issue #7: one whole user scenario through the browser, against the real
 * running application. Nothing is prepared behind the UI: it starts from the
 * seed data, and the administrator, Dana and Yossi each use a browser of their
 * own, at the same time.
 */
class FullScenarioUiTest extends UiTestBase {

	private static void searchFor(Page on, String participants) {
		Locator search = panel(on, "חיפוש חדר");
		field(search, "תאריך").fill("2027-01-10");
		field(search, "משעה").fill("10:00");
		field(search, "עד שעה").fill("12:00");
		field(search, "משתתפים").fill(participants);
		button(search, "חיפוש").click();
	}

	@Test
	void aRoomIsAddedBookedWaitedForCancelledAndBookedAgain() {
		// 1. The administrator adds room 72-101 and opens it on 10/01/2027 from 08:00 to 16:00.
		Page admin = page;
		logIn(admin, ADMIN_ID, ADMIN_EMAIL);
		Locator roomsPanel = panel(admin, "חדרים");
		field(roomsPanel, "בניין").fill("72");
		field(roomsPanel, "מספר חדר").fill("101");
		field(roomsPanel, "קיבולת").fill("4");
		button(roomsPanel, "הוספת חדר").click();
		assertThat(roomsPanel.getByRole(AriaRole.STATUS)).hasText("החדר 72-101 נוסף, עד 4 משתתפים");
		field(roomsPanel, "חדר").selectOption(new SelectOption().setLabel("72-101 (עד 4 משתתפים)"));
		field(roomsPanel, "תאריך").fill("2027-01-10");
		field(roomsPanel, "משעה").fill("08:00");
		field(roomsPanel, "עד שעה").fill("16:00");
		button(roomsPanel, "הוספת זמינות").click();
		assertThat(roomsPanel.getByRole(AriaRole.STATUS))
				.hasText("החדר 72-101 פתוח לשריון ב-10/01/2027, 08:00–16:00");

		// 2. Dana finds the room free from 10:00 to 12:00 for three people and books it.
		Page dana = newBrowserPage();
		logIn(dana, DANA_ID, DANA_EMAIL);
		searchFor(dana, "3");
		Locator danaSearch = panel(dana, "חיפוש חדר");
		assertThat(danaSearch.getByRole(AriaRole.LISTITEM)).hasCount(1);
		button(danaSearch, "שריון חדר 72-101").click();
		assertThat(danaSearch.getByRole(AriaRole.STATUS)).hasText("החדר 72-101 שוריין ל-10/01/2027, 10:00–12:00");
		openTab(dana, "השריונים שלי");
		assertThat(panel(dana, "השריונים שלי").getByRole(AriaRole.LISTITEM)).containsText("פעיל");

		// 3. Yossi wants the same time, finds no free room, and joins the waitlist for 72-101.
		Page yossi = newBrowserPage();
		logIn(yossi, YOSSI_ID, YOSSI_EMAIL);
		searchFor(yossi, "2");
		Locator yossiSearch = panel(yossi, "חיפוש חדר");
		assertThat(yossiSearch.getByText("אין חדר פנוי בזמן הזה")).isVisible();
		button(yossiSearch, "מעבר לרשימת ההמתנה").click();
		Locator waitlist = panel(yossi, "רשימת המתנה");
		field(waitlist, "בניין").fill("72");
		field(waitlist, "חדר").fill("101");
		button(waitlist, "הצטרפות לרשימת ההמתנה").click();
		assertThat(waitlist.getByRole(AriaRole.STATUS))
				.hasText("נוספת לרשימת ההמתנה לחדר 72-101 ב-10/01/2027, 10:00–12:00");

		// 4. Dana cancels her booking.
		Locator mine = panel(dana, "השריונים שלי");
		button(mine, "ביטול השריון").click();
		button(mine, "כן, לבטל").click();
		assertThat(mine.getByRole(AriaRole.STATUS)).hasText("השריון בוטל");
		assertThat(mine.getByRole(AriaRole.LISTITEM)).containsText("בוטל");

		// 5. Yossi is told the room is free, finds it in a new search, and books it.
		openTab(yossi, "התראות");
		assertThat(panel(yossi, "התראות").getByRole(AriaRole.LISTITEM))
				.containsText("חדר 72-101 התפנה ב-2027-01-10 בשעות 10:00–12:00");
		openTab(yossi, "חיפוש חדר");
		button(yossiSearch, "חיפוש").click();
		button(yossiSearch, "שריון חדר 72-101").click();
		assertThat(yossiSearch.getByRole(AriaRole.STATUS)).hasText("החדר 72-101 שוריין ל-10/01/2027, 10:00–12:00");
		openTab(yossi, "השריונים שלי");
		assertThat(panel(yossi, "השריונים שלי").getByRole(AriaRole.LISTITEM)).containsText("פעיל");

		// 6. Dana's search for the same time now finds nothing: the room is Yossi's.
		openTab(dana, "חיפוש חדר");
		button(danaSearch, "חיפוש").click();
		assertThat(danaSearch.getByText("אין חדר פנוי בזמן הזה")).isVisible();
	}
}
