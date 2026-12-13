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
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Story 3 in the UI: a student sees their bookings and cancels one. Dana has
 * an active booking of 72-101 on 2027-01-10 from 10:00 to 12:00 and a
 * cancelled one on 2027-01-12; Yossi has a booking of his own.
 */
class MyBookingsUiTest extends UiTestBase {

	private static final LocalDate DAY = LocalDate.of(2027, 1, 10);

	@Autowired
	RoomRepository rooms;

	@Autowired
	AvailabilityRepository availability;

	@Autowired
	BookingRepository bookings;

	@BeforeEach
	void danaHasAnActiveAndACancelledBooking() {
		rooms.saveAll(List.of(new Room(72, 101, 10)));
		availability.saveAll(List.of(
				new Availability(72, 101, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0)),
				new Availability(72, 101, DAY.plusDays(2), LocalTime.of(8, 0), LocalTime.of(16, 0))));
		bookings.saveAll(List.of(
				new Booking("b-cancelled", DANA_ID, 72, 101, DAY.plusDays(2),
						LocalTime.of(14, 0), LocalTime.of(16, 0), 2, BookingStatus.CANCELLED),
				new Booking("b-active", DANA_ID, 72, 101, DAY,
						LocalTime.of(10, 0), LocalTime.of(12, 0), 3, BookingStatus.ACTIVE),
				new Booking("b-yossi", YOSSI_ID, 72, 101, DAY,
						LocalTime.of(13, 0), LocalTime.of(15, 0), 4, BookingStatus.ACTIVE)));
	}

	private Locator mine() {
		return panel("השריונים שלי");
	}

	private Locator items() {
		return mine().getByRole(AriaRole.LISTITEM);
	}

	private BookingStatus statusOf(String id) {
		return bookings.findAll().stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow().status();
	}

	@Test
	void aStudentSeesOnlyTheirOwnBookingsByDateWithTheirStatus() {
		logIn(DANA_ID, DANA_EMAIL);

		openTab("השריונים שלי");

		assertThat(items()).hasCount(2);
		assertThat(items().first()).containsText("חדר 72-101");
		assertThat(items().first()).containsText("10/01/2027, 10:00–12:00");
		assertThat(items().first()).containsText("3 משתתפים");
		assertThat(items().first()).containsText("פעיל");
		assertThat(items().last()).containsText("12/01/2027, 14:00–16:00");
		assertThat(items().last()).containsText("בוטל");
		// Only the active booking can be cancelled.
		assertThat(button(mine(), "ביטול השריון")).hasCount(1);
	}

	@Test
	void aStudentCancelsABookingAfterConfirming() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("השריונים שלי");

		button(mine(), "ביטול השריון").click();
		assertThat(mine().getByText("לבטל את השריון?")).isVisible();
		button(mine(), "כן, לבטל").click();

		assertThat(mine().getByRole(AriaRole.STATUS)).hasText("השריון בוטל");
		assertThat(items().first()).containsText("בוטל");
		assertThat(button(mine(), "ביטול השריון")).hasCount(0);
		assertThat(statusOf("b-active")).isEqualTo(BookingStatus.CANCELLED);
	}

	@Test
	void notConfirmingKeepsTheBooking() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("השריונים שלי");

		button(mine(), "ביטול השריון").click();
		button(mine(), "לא, להשאיר").click();

		assertThat(items().first()).containsText("פעיל");
		assertThat(button(mine(), "ביטול השריון")).hasCount(1);
		assertThat(statusOf("b-active")).isEqualTo(BookingStatus.ACTIVE);
	}

	@Test
	void aBookingCancelledInAnotherTabSaysSo() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("השריונים שלי");
		// Dana cancels it in another tab while this one still shows it as active.
		bookings.saveAll(bookings.findAll().stream()
				.map(b -> b.id().equals("b-active") ? new Booking(b.id(), b.userId(), b.building(), b.number(),
						b.date(), b.from(), b.to(), b.participants(), BookingStatus.CANCELLED) : b)
				.toList());

		button(mine(), "ביטול השריון").click();
		button(mine(), "כן, לבטל").click();

		assertThat(mine().getByRole(AriaRole.ALERT)).hasText("השריון הזה כבר בוטל");
		assertThat(items().first()).containsText("בוטל");
	}

	@Test
	void noBookingsShowsAnEmptyState() {
		bookings.saveAll(List.of());
		logIn(DANA_ID, DANA_EMAIL);

		openTab("השריונים שלי");

		assertThat(mine().getByText("אין שריונים עדיין")).isVisible();
		assertThat(items()).hasCount(0);
	}
}
