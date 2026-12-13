package com.codeday.rooms.ui;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/** Stories 5 and 6 in the UI: an administrator adds rooms and opens them for booking. */
class AdminRoomsUiTest extends UiTestBase {

	private static final LocalDate DAY = LocalDate.of(2027, 1, 10);

	@Autowired
	RoomRepository rooms;

	@Autowired
	AvailabilityRepository availability;

	private Locator roomsPanel() {
		return panel("חדרים");
	}

	private void addRoom(String building, String number, String capacity) {
		field(roomsPanel(), "בניין").fill(building);
		field(roomsPanel(), "מספר חדר").fill(number);
		field(roomsPanel(), "קיבולת").fill(capacity);
		button(roomsPanel(), "הוספת חדר").click();
	}

	private void addWindow(String room, String date, String from, String to) {
		field(roomsPanel(), "חדר").selectOption(new SelectOption().setLabel(room));
		field(roomsPanel(), "תאריך").fill(date);
		field(roomsPanel(), "משעה").fill(from);
		field(roomsPanel(), "עד שעה").fill(to);
		button(roomsPanel(), "הוספת זמינות").click();
	}

	private Locator windows() {
		return roomsPanel().getByRole(AriaRole.LISTITEM);
	}

	@Test
	void anAdministratorStartsOnTheRoomsTab() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		assertThat(tab("חדרים")).hasAttribute("aria-selected", "true");
		assertThat(tab("חיפוש חדר")).hasCount(0);
		assertThat(tab("השריונים שלי")).hasCount(0);
	}

	@Test
	void anAdministratorAddsARoom() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		addRoom("72", "101", "10");

		assertThat(roomsPanel().getByRole(AriaRole.STATUS)).hasText("החדר 72-101 נוסף, עד 10 משתתפים");
		assertThat(field(roomsPanel(), "חדר").locator("option", new Locator.LocatorOptions().setHasText("72-101")))
				.hasCount(1);
		assertThat(rooms.findAll()).containsExactly(new Room(72, 101, 10));
	}

	@Test
	void anAdministratorAddsARoomWithAllItsDetails() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		roomsPanel().getByText("פרטים נוספים (לא חובה)").click();
		field(roomsPanel(), "שם החדר").fill("M1");
		field(roomsPanel(), "סוג החדר").fill("חדר ישיבות גדול");
		field(roomsPanel(), "שימוש").fill("ישיבות ופגישות מקוונות");
		field(roomsPanel(), "ציוד כללי").fill("שולחן גדול וכיסאות");
		field(roomsPanel(), "ציוד טכנולוגי").fill("מערכת סיסקו ספארק");
		addRoom("1", "103", "10");

		assertThat(roomsPanel().getByRole(AriaRole.STATUS)).hasText("החדר M1 (1-103) נוסף, עד 10 משתתפים");
		assertThat(rooms.findAll()).containsExactly(new Room(1, 103, 10, "M1", "חדר ישיבות גדול",
				"ישיבות ופגישות מקוונות", "שולחן גדול וכיסאות", "מערכת סיסקו ספארק"));
		assertThat(field(roomsPanel(), "חדר").locator("option", new Locator.LocatorOptions().setHasText("M1 · 1-103")))
				.hasCount(1);
		// The form is empty again for the next room.
		assertThat(field(roomsPanel(), "שם החדר")).hasValue("");
	}

	@Test
	void theSpaceSaysWhenItsRoomsAreNotInTheSystemYetAndShowsEachOneAdded() {
		logIn(ADMIN_ID, ADMIN_EMAIL);
		openTab("המרחב");
		Locator map = panel("המרחב").getByRole(AriaRole.GROUP,
				new Locator.GetByRoleOptions().setName("מפת מרחב ה-eXlab"));

		assertThat(panel("המרחב").getByText("החדרים של המרחב עוד לא נוספו למערכת", new Locator.GetByTextOptions()
				.setExact(false))).isVisible();
		assertThat(map.getByRole(AriaRole.BUTTON)).hasCount(0);

		openTab("חדרים");
		roomsPanel().getByText("פרטים נוספים (לא חובה)").click();
		// A plain hyphen matches the en dash in the map's name.
		field(roomsPanel(), "שם החדר").fill("W2-W3");
		addRoom("1", "106", "8");
		assertThat(roomsPanel().getByRole(AriaRole.STATUS)).containsText("נוסף");
		openTab("המרחב");

		assertThat(map.getByRole(AriaRole.BUTTON)).hasCount(1);
		assertThat(button(map, "W2")).containsText("8 כיסאות");
	}

	@Test
	void addingARoomThatExistsSaysSo() {
		rooms.saveAll(List.of(new Room(72, 101, 10)));
		logIn(ADMIN_ID, ADMIN_EMAIL);

		addRoom("72", "101", "6");

		assertThat(roomsPanel().getByRole(AriaRole.ALERT)).hasText("החדר הזה כבר קיים");
		assertThat(rooms.findAll()).containsExactly(new Room(72, 101, 10));
	}

	@Test
	void aCapacityBelowOneIsCaughtInTheForm() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		addRoom("72", "101", "0");

		assertThat(roomsPanel().getByRole(AriaRole.ALERT))
				.hasText("בניין, מספר חדר וקיבולת צריכים להיות מספרים שלמים וחיוביים");
		// The form caught it, not the server: the server's answer would not mark the field.
		assertThat(field(roomsPanel(), "קיבולת")).hasAttribute("aria-invalid", "true");
		assertThat(field(roomsPanel(), "קיבולת")).isFocused();
		assertThat(rooms.findAll()).isEmpty();
	}

	@Test
	void withNoRoomsYetTheAvailabilityFormWaitsForOne() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		assertThat(roomsPanel().getByText("עוד אין חדרים. אפשר להוסיף חדר בטופס למעלה.")).isVisible();
		assertThat(button(roomsPanel(), "הוספת זמינות")).isDisabled();

		addRoom("72", "101", "10");

		assertThat(button(roomsPanel(), "הוספת זמינות")).isEnabled();
	}

	@Test
	void anAdministratorOpensARoomForBooking() {
		rooms.saveAll(List.of(new Room(72, 101, 10)));
		logIn(ADMIN_ID, ADMIN_EMAIL);

		addWindow("72-101 (עד 10 משתתפים)", "2027-01-10", "08:00", "12:00");

		assertThat(roomsPanel().getByRole(AriaRole.STATUS))
				.hasText("החדר 72-101 פתוח לשריון ב-10/01/2027, 08:00–12:00");
		assertThat(windows()).hasCount(1);
		assertThat(windows().first()).hasText("10/01/2027, 08:00–12:00");
	}

	@Test
	void aWindowThatOverlapsAnotherIsMergedIntoIt() {
		rooms.saveAll(List.of(new Room(72, 101, 10)));
		availability.saveAll(List.of(new Availability(72, 101, DAY, LocalTime.of(8, 0), LocalTime.of(12, 0))));
		logIn(ADMIN_ID, ADMIN_EMAIL);
		assertThat(windows()).hasCount(1);

		addWindow("72-101 (עד 10 משתתפים)", "2027-01-10", "10:00", "14:00");

		assertThat(roomsPanel().getByRole(AriaRole.STATUS))
				.hasText("החדר 72-101 פתוח לשריון ב-10/01/2027, 08:00–14:00");
		assertThat(windows()).hasCount(1);
		assertThat(windows().first()).hasText("10/01/2027, 08:00–14:00");
	}

	@Test
	void choosingAnotherRoomShowsItsWindows() {
		rooms.saveAll(List.of(new Room(12, 102, 8), new Room(72, 101, 10)));
		availability.saveAll(List.of(new Availability(72, 101, DAY, LocalTime.of(8, 0), LocalTime.of(12, 0))));
		logIn(ADMIN_ID, ADMIN_EMAIL);
		// Rooms are listed by building, so 12-102 is chosen first, and it has no windows yet.
		assertThat(roomsPanel().getByText("אין זמינות לחדר הזה עדיין")).isVisible();

		field(roomsPanel(), "חדר").selectOption(new SelectOption().setLabel("72-101 (עד 10 משתתפים)"));

		assertThat(windows()).hasCount(1);
		assertThat(windows().first()).hasText("10/01/2027, 08:00–12:00");
	}

	@Test
	void aPastDateIsCaughtInTheAvailabilityForm() {
		rooms.saveAll(List.of(new Room(72, 101, 10)));
		logIn(ADMIN_ID, ADMIN_EMAIL);

		addWindow("72-101 (עד 10 משתתפים)", "2026-12-13", "08:00", "12:00");

		assertThat(roomsPanel().getByRole(AriaRole.ALERT)).hasText("התאריך כבר עבר");
		assertThat(availability.findAll()).isEmpty();
	}
}
