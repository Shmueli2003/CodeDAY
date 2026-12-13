package com.codeday.rooms.ui;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Notification;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.NotificationRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Story 4 in the UI: join the waitlist for a taken room and read notifications.
 * Room 72-101 can be booked on 2027-01-10 from 08:00 to 16:00, and Yossi has
 * booked it from 10:00 to 12:00.
 */
class WaitlistUiTest extends UiTestBase {

	private static final LocalDate DAY = LocalDate.of(2027, 1, 10);

	@Autowired
	RoomRepository rooms;

	@Autowired
	AvailabilityRepository availability;

	@Autowired
	BookingRepository bookings;

	@Autowired
	NotificationRepository notifications;

	@BeforeEach
	void roomTakenByYossiFromTenToTwelve() {
		rooms.saveAll(List.of(new Room(72, 101, 10)));
		availability.saveAll(List.of(new Availability(72, 101, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0))));
		bookings.saveAll(List.of(new Booking("b-yossi", YOSSI_ID, 72, 101, DAY,
				LocalTime.of(10, 0), LocalTime.of(12, 0), 3, BookingStatus.ACTIVE)));
	}

	private void fillWaitlistForm(String from, String to) {
		fillWaitlistForm("2027-01-10", from, to);
	}

	private void fillWaitlistForm(String date, String from, String to) {
		var waitlist = panel("רשימת המתנה");
		field(waitlist, "בניין").fill("72");
		field(waitlist, "חדר").fill("101");
		field(waitlist, "תאריך").fill(date);
		field(waitlist, "משעה").fill(from);
		field(waitlist, "עד שעה").fill(to);
		button(waitlist, "הצטרפות לרשימת ההמתנה").click();
	}

	@Test
	void aStudentJoinsTheWaitlistForATakenTime() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");

		fillWaitlistForm("10:00", "12:00");

		assertThat(page.getByRole(AriaRole.STATUS)).hasText("נוספת לרשימת ההמתנה לחדר 72-101 ב-10/01/2027, 10:00–12:00");
		// In right-to-left text a range like 10:00–12:00 would show reversed; it sits in a left-to-right isolate.
		assertThat(page.getByRole(AriaRole.STATUS).locator("bdi[dir=ltr]")).hasText("10:00–12:00");
	}

	@Test
	void aFreeTimeTellsTheStudentToBookInstead() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");

		fillWaitlistForm("13:00", "15:00");

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("הזמן הזה פנוי, אפשר לשריין את החדר במקום להמתין");
	}

	@Test
	void anEndBeforeTheStartIsCaughtInTheForm() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");

		fillWaitlistForm("12:00", "10:00");

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("שעת הסיום צריכה להיות אחרי שעת ההתחלה");
	}

	@Test
	void aStartTimeThatAlreadyPassedTodayIsCaughtInTheForm() {
		// The browser's clock, like the server's, stands at 2026-12-14 08:00 in Israel.
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");

		fillWaitlistForm("2026-12-14", "07:00", "09:00");

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("שעת ההתחלה כבר עברה");
	}

	@Test
	void aStartInTheCurrentMinuteThatAlreadyBeganIsCaughtInTheForm() {
		// 08:00:30: a start at 08:00 has passed by half a minute, as the server counts it.
		page.clock().setFixedTime("2026-12-14T06:00:30Z");
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");

		fillWaitlistForm("2026-12-14", "08:00", "09:00");

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("שעת ההתחלה כבר עברה");
	}

	@Test
	void aBuildingThatIsNotAWholePositiveNumberIsCaughtInTheForm() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");
		var waitlist = panel("רשימת המתנה");
		field(waitlist, "בניין").fill("-5");
		field(waitlist, "חדר").fill("101");
		field(waitlist, "תאריך").fill("2027-01-10");
		field(waitlist, "משעה").fill("10:00");
		field(waitlist, "עד שעה").fill("12:00");

		button(waitlist, "הצטרפות לרשימת ההמתנה").click();

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("בניין ומספר חדר צריכים להיות מספרים שלמים וחיוביים");
		assertThat(field(waitlist, "בניין")).hasAttribute("aria-invalid", "true");
	}

	@Test
	void anotherRejectionByTheServerIsNotCalledAFreeTime() {
		// The room is taken, so the server's INVALID is about something else (its clock, say).
		page.route("**/api/waitlist", route -> route.fulfill(new Route.FulfillOptions().setStatus(400)
				.setContentType("application/json").setBody("{\"error\":\"INVALID\",\"message\":\"no\"}")));
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");

		fillWaitlistForm("10:00", "12:00");

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("הפרטים לא תקינים. בדקו את החדר, התאריך והשעות");
	}

	@Test
	void joiningTwiceSaysTheStudentIsAlreadyWaiting() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("רשימת המתנה");
		fillWaitlistForm("10:00", "12:00");
		assertThat(page.getByRole(AriaRole.STATUS)).isVisible();

		fillWaitlistForm("10:00", "12:00");

		assertThat(page.getByRole(AriaRole.ALERT)).hasText("כבר נרשמת לרשימת ההמתנה לזמן הזה");
	}

	@Test
	void aStudentReadsTheirNotificationsNewestFirst() {
		notifications.saveAll(List.of(
				new Notification("n-old", DANA_ID, "הודעה ישנה", Instant.parse("2026-12-14T05:00:00Z"), true),
				new Notification("n-new", DANA_ID, "חדר 72-101 התפנה", Instant.parse("2026-12-14T06:00:00Z"), false)));
		logIn(DANA_ID, DANA_EMAIL);

		openTab("התראות");

		assertThat(page.getByRole(AriaRole.LISTITEM)).hasCount(2);
		assertThat(page.getByRole(AriaRole.LISTITEM).first()).containsText("חדר 72-101 התפנה");
		assertThat(page.getByRole(AriaRole.LISTITEM).last()).containsText("הודעה ישנה");
		// A screen reader can't see the blue dot, so an unread notification also says so in words.
		assertThat(page.getByRole(AriaRole.LISTITEM).first()).containsText("חדש");
		assertThat(page.getByRole(AriaRole.LISTITEM).last()).not().containsText("חדש");
	}

	@Test
	void aNotificationThatCameWhileTheTabWasOpenShowsWhenTheStudentComesBack() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("התראות");
		assertThat(page.getByText("אין התראות")).isVisible();

		notifications.saveAll(List.of(new Notification("n-new", DANA_ID, "חדר 72-101 התפנה",
				Instant.parse("2026-12-14T06:00:00Z"), false)));
		comeBackToThePage();

		assertThat(page.getByRole(AriaRole.LISTITEM)).containsText("חדר 72-101 התפנה");
	}

	@Test
	void theNotificationsTabSaysHowManyAreNew() {
		logIn(DANA_ID, DANA_EMAIL);
		notifications.saveAll(List.of(
				new Notification("n-1", DANA_ID, "ראשונה", Instant.parse("2026-12-14T05:00:00Z"), false),
				new Notification("n-2", DANA_ID, "שנייה", Instant.parse("2026-12-14T05:30:00Z"), false)));

		comeBackToThePage();
		assertThat(tab("התראות")).containsText("2 חדשות");

		openTab("התראות");
		assertThat(tab("התראות")).hasText("התראות");
	}

	/** The tab was in the background and the student returns to it. */
	private void comeBackToThePage() {
		page.evaluate("() => document.dispatchEvent(new Event('visibilitychange'))");
	}

	@Test
	void htmlInANotificationIsShownAsText() {
		notifications.saveAll(List.of(new Notification("n-html", DANA_ID,
				"<img src=x onerror=\"document.title='hacked'\"> חדר פנוי",
				Instant.parse("2026-12-14T06:00:00Z"), false)));
		logIn(DANA_ID, DANA_EMAIL);

		openTab("התראות");

		assertThat(page.getByRole(AriaRole.LISTITEM)).containsText("<img src=x");
		assertThat(page.locator("#notifications img")).hasCount(0);
		assertThat(page).hasTitle("חדרי לימוד");
	}

	@Test
	void aTimeRangeInANotificationReadsLeftToRight() {
		notifications.saveAll(List.of(new Notification("n-range", DANA_ID,
				"חדר 72-101 התפנה ב-2027-01-10 בשעות 10:00–12:00. אפשר לשריין אותו עכשיו.",
				Instant.parse("2026-12-14T06:00:00Z"), false)));
		logIn(DANA_ID, DANA_EMAIL);

		openTab("התראות");

		assertThat(page.getByRole(AriaRole.LISTITEM)).containsText("בשעות 10:00–12:00. אפשר לשריין");
		assertThat(page.getByRole(AriaRole.LISTITEM).locator("bdi[dir=ltr]")).hasText("10:00–12:00");
	}

	@Test
	void noNotificationsShowsAnEmptyState() {
		logIn(DANA_ID, DANA_EMAIL);

		openTab("התראות");

		assertThat(page.getByText("אין התראות")).isVisible();
	}
}
