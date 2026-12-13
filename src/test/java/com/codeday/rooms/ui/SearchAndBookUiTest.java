package com.codeday.rooms.ui;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Stories 1 and 2 in the UI: find a free room and book it. Rooms 12-102 (8
 * seats), 35-204 (2 seats) and 72-101 (10 seats) can all be booked on
 * 2027-01-10 from 08:00 to 16:00.
 */
class SearchAndBookUiTest extends UiTestBase {

	private static final LocalDate DAY = LocalDate.of(2027, 1, 10);

	@Autowired
	RoomRepository rooms;

	@Autowired
	AvailabilityRepository availability;

	@Autowired
	BookingRepository bookings;

	@BeforeEach
	void threeRoomsOpenAllDay() {
		rooms.saveAll(List.of(new Room(12, 102, 8), new Room(35, 204, 2), new Room(72, 101, 10)));
		availability.saveAll(List.of(
				new Availability(12, 102, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0)),
				new Availability(35, 204, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0)),
				new Availability(72, 101, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0))));
	}

	private Locator search() {
		return panel("חיפוש חדר");
	}

	private void searchFor(String date, String from, String to, String participants) {
		field(search(), "תאריך").fill(date);
		field(search(), "משעה").fill(from);
		field(search(), "עד שעה").fill(to);
		field(search(), "משתתפים").fill(participants);
		button(search(), "חיפוש").click();
	}

	private Locator results() {
		return search().getByRole(AriaRole.LISTITEM);
	}

	@Test
	void aStudentStartsOnTheSearchTab() {
		logIn(DANA_ID, DANA_EMAIL);

		assertThat(tab("חיפוש חדר")).hasAttribute("aria-selected", "true");
		assertThat(tab("השריונים שלי")).isVisible();
		assertThat(tab("חדרים")).hasCount(0);
	}

	@Test
	void theSearchListsTheFreeRoomsThatFitByBuildingAndNumber() {
		logIn(DANA_ID, DANA_EMAIL);

		searchFor("2027-01-10", "10:00", "12:00", "4");

		assertThat(search().getByText("2 חדרים פנויים")).isVisible();
		assertThat(results()).hasCount(2);
		assertThat(results().first()).containsText("חדר 12-102");
		assertThat(results().first()).containsText("עד 8 משתתפים");
		assertThat(results().last()).containsText("חדר 72-101");
	}

	@Test
	void aStudentBooksAFreeRoom() {
		logIn(DANA_ID, DANA_EMAIL);
		searchFor("2027-01-10", "10:00", "12:00", "4");

		button(search(), "שריון חדר 72-101").click();

		assertThat(search().getByRole(AriaRole.STATUS))
				.hasText("החדר 72-101 שוריין ל-10/01/2027, 10:00–12:00");
		// The booked room is no longer free at that time.
		assertThat(results()).hasCount(1);
		assertThat(search().getByText("חדר אחד פנוי")).isVisible();
	}

	@Test
	void noFreeRoomOffersTheWaitlistWithTheSameTimes() {
		bookings.saveAll(List.of(new Booking("b-yossi", YOSSI_ID, 72, 101, DAY,
				LocalTime.of(10, 0), LocalTime.of(12, 0), 9, BookingStatus.ACTIVE)));
		logIn(DANA_ID, DANA_EMAIL);
		// Only 72-101 seats nine, and Yossi has it.
		searchFor("2027-01-10", "10:00", "12:00", "9");
		assertThat(search().getByText("אין חדר פנוי בזמן הזה")).isVisible();

		button(search(), "מעבר לרשימת ההמתנה").click();

		assertThat(tab("רשימת המתנה")).hasAttribute("aria-selected", "true");
		assertThat(field(panel("רשימת המתנה"), "תאריך")).hasValue("2027-01-10");
		assertThat(field(panel("רשימת המתנה"), "משעה")).hasValue("10:00");
		assertThat(field(panel("רשימת המתנה"), "עד שעה")).hasValue("12:00");
	}

	@Test
	void aRoomBookedBySomeoneElseMeanwhileShowsAClearMessage() {
		logIn(DANA_ID, DANA_EMAIL);
		searchFor("2027-01-10", "10:00", "12:00", "4");
		assertThat(results()).hasCount(2);
		// Yossi books 72-101 while Dana is still looking at the results.
		bookings.saveAll(List.of(new Booking("b-yossi", YOSSI_ID, 72, 101, DAY,
				LocalTime.of(11, 0), LocalTime.of(13, 0), 3, BookingStatus.ACTIVE)));

		button(search(), "שריון חדר 72-101").click();

		assertThat(search().getByRole(AriaRole.ALERT))
				.hasText("מישהו שריין את החדר הזה בינתיים. אפשר לבחור חדר אחר או להצטרף לרשימת ההמתנה");
		assertThat(results()).hasCount(1);
	}

	@Test
	void anEndBeforeTheStartIsCaughtInTheSearchForm() {
		logIn(DANA_ID, DANA_EMAIL);

		searchFor("2027-01-10", "12:00", "10:00", "4");

		assertThat(search().getByRole(AriaRole.ALERT)).hasText("שעת הסיום צריכה להיות אחרי שעת ההתחלה");
		assertThat(results()).hasCount(0);
	}

	@Test
	void zeroParticipantsIsCaughtInTheSearchForm() {
		logIn(DANA_ID, DANA_EMAIL);

		searchFor("2027-01-10", "10:00", "12:00", "0");

		assertThat(search().getByRole(AriaRole.ALERT)).hasText("צריך לפחות משתתף אחד");
	}

	@Test
	void anEmptyFieldIsCaughtInTheSearchForm() {
		logIn(DANA_ID, DANA_EMAIL);

		searchFor("2027-01-10", "10:00", "12:00", "");

		assertThat(search().getByRole(AriaRole.ALERT)).hasText("צריך למלא את כל השדות");
		assertThat(field(search(), "משתתפים")).hasAttribute("aria-invalid", "true");
	}
}
