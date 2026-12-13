package com.codeday.rooms.ui;

import java.util.List;
import java.util.regex.Pattern;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The eXlab demo data (data/demo) in the UI: the space and its map, and each
 * room's name, type, use, furniture and technology wherever a room shows. On
 * 2027-02-22 Yossi has M1 (1-103) from 10:00 to 12:00 and M2 (1-104) from 14:00
 * to 16:00, and on 2027-02-23 W1 (1-102) from 09:00 to 12:00.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"app.data-dir=target/test-data/ui-space", "app.seed-dir=data/demo", "app.fixed-time=2026-12-14T08:00" })
class SpaceUiTest extends UiTestBase {

	private static final List<String> ROOMS = List.of("GR", "W1", "M1", "M2", "CS1–CS10", "W2–W3", "W4");

	private Locator space() {
		return panel("המרחב");
	}

	private Locator map() {
		return space().getByRole(AriaRole.GROUP, new Locator.GetByRoleOptions().setName("מפת מרחב ה-eXlab"));
	}

	private Locator details() {
		return space().getByRole(AriaRole.REGION, new Locator.GetByRoleOptions().setName("פרטי החדר"));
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

	private Locator resultRow(Locator within, String title) {
		return within.getByRole(AriaRole.LISTITEM).filter(new Locator.FilterOptions().setHasText(title));
	}

	/** The photo is on the screen and its file came: an image that failed has no width. */
	private void assertLoaded(Locator photo) {
		photo.scrollIntoViewIfNeeded();
		assertThat(photo).hasJSProperty("complete", true);
		assertThat((Integer) photo.evaluate("img => img.naturalWidth")).isGreaterThan(0);
	}

	@Test
	void theSpaceTabShowsTheEXlabWithEveryRoomOnItsMap() {
		logIn(DANA_ID, DANA_EMAIL);

		openTab("המרחב");

		assertThat(space().getByRole(AriaRole.HEADING, new Locator.GetByRoleOptions().setName("מרחב ה-eXlab")))
				.isVisible();
		assertThat(space()).containsText("כ-700 מ\"ר");
		assertThat(map().getByRole(AriaRole.BUTTON)).hasCount(ROOMS.size());
		for (String room : ROOMS) {
			assertThat(button(map(), room)).isVisible();
		}
		assertThat(button(map(), "M1")).containsText("חדר ישיבות גדול");
		assertThat(button(map(), "M1")).containsText("10 כיסאות");
	}

	@Test
	void theOpenAreasAreOnTheMapButCannotBeChosen() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("המרחב");

		assertThat(map()).containsText("Open Space");
		assertThat(map()).containsText("Auditorium");
		assertThat(button(map(), "Open Space")).hasCount(0);
		assertThat(button(map(), "Auditorium")).hasCount(0);
	}

	@Test
	void choosingARoomShowsAllItsDetailsAndWhenItIsOpen() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("המרחב");

		button(map(), "M1").click();

		assertThat(button(map(), "M1")).hasAttribute("aria-pressed", "true");
		Locator heading = details().getByRole(AriaRole.HEADING, new Locator.GetByRoleOptions().setLevel(3));
		assertThat(heading).hasText("M1 · חדר ישיבות גדול");
		assertThat(heading).isFocused();
		assertThat(details()).containsText("חדר 1-103 · 10 כיסאות");
		assertThat(details()).containsText("ישיבות, פגישות מקוונות, הדרכה לקבוצות קטנות והדרכה מקוונת מרובת משתתפים");
		assertThat(details()).containsText("שולחן גדול וכיסאות, ריהוט אחסון");
		assertThat(details()).containsText("מערכת סיסקו ספארק");
		Locator open = details().getByRole(AriaRole.LISTITEM);
		assertThat(open).hasCount(5);
		assertThat(open.first()).hasText("14/12/2026, 08:00–20:00");
		assertThat(open.nth(1)).hasText("15/12/2026, 08:00–20:00");

		button(map(), "M2").click();

		assertThat(button(map(), "M1")).hasAttribute("aria-pressed", "false");
		assertThat(heading).hasText("M2 · חדר ישיבות קטן");
		assertThat(details()).containsText("מסך נגיעה חכם");
	}

	@Test
	void theSpaceShowsAPhotoOfItsOpenSpace() {
		logIn(DANA_ID, DANA_EMAIL);

		openTab("המרחב");

		Locator photo = space().getByRole(AriaRole.IMG, new Locator.GetByRoleOptions().setName("ה-Open Space של ה-eXlab"));
		assertThat(photo).isVisible();
		assertLoaded(photo);
		assertThat(space()).containsText("צילום: המכללה האקדמית ספיר");
	}

	@Test
	void choosingARoomShowsItsPhotosAndARoomWithoutPhotosShowsNone() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("המרחב");
		Locator photos = details().getByRole(AriaRole.IMG);

		button(map(), "W2–W3").click();

		assertThat(photos).hasCount(3);
		for (int i = 0; i < 3; i++) {
			assertThat(photos.nth(i)).hasAttribute("alt", Pattern.compile("^אזור העבודה W2–W3: .+"));
			assertLoaded(photos.nth(i));
		}
		assertThat(details()).containsText("צילום: המכללה האקדמית ספיר");

		button(map(), "M1").click();

		assertThat(photos).hasCount(1);
		assertThat(details().getByRole(AriaRole.IMG, new Locator.GetByRoleOptions().setName("חדר הישיבות M1"))).isVisible();
		assertLoaded(photos.first());

		button(map(), "GR").click();

		assertThat(photos).hasCount(0);
		assertThat(details()).not().containsText("צילום");
	}

	@Test
	void onAPhoneARoomsPhotosFitTheScreen() {
		page.setViewportSize(375, 812);
		logIn(DANA_ID, DANA_EMAIL);
		openTab("המרחב");

		button(map(), "W2–W3").click();

		Locator photos = details().getByRole(AriaRole.IMG);
		assertThat(photos).hasCount(3);
		for (int i = 0; i < 3; i++) {
			photos.nth(i).scrollIntoViewIfNeeded();
			BoundingBox box = photos.nth(i).boundingBox();
			assertThat(box.x).isGreaterThanOrEqualTo(0);
			assertThat(box.x + box.width).isLessThanOrEqualTo(375);
		}
		assertThat((Integer) page.evaluate("() => document.documentElement.scrollWidth")).isLessThanOrEqualTo(375);
	}

	@Test
	void aRoomCanBeChosenWithTheKeyboard() {
		logIn(DANA_ID, DANA_EMAIL);
		openTab("המרחב");

		button(map(), "W4").focus();
		page.keyboard().press("Enter");

		assertThat(details().getByRole(AriaRole.HEADING, new Locator.GetByRoleOptions().setLevel(3)))
				.hasText("W4 · אזור עבודה נוח");
		assertThat(details()).containsText("ספות ישיבה, פופים");
	}

	@Test
	void anAdministratorSeesTheSpaceToo() {
		logIn(ADMIN_ID, ADMIN_EMAIL);

		openTab("המרחב");

		assertThat(map().getByRole(AriaRole.BUTTON)).hasCount(ROOMS.size());
	}

	@Test
	void onAPhoneTheMapFitsTheScreen() {
		page.setViewportSize(375, 812);
		logIn(DANA_ID, DANA_EMAIL);
		openTab("המרחב");

		for (String room : ROOMS) {
			BoundingBox box = button(map(), room).boundingBox();
			assertThat(box.x).as(room).isGreaterThanOrEqualTo(0);
			assertThat(box.x + box.width).as(room).isLessThanOrEqualTo(375);
		}
		assertThat((Integer) page.evaluate("() => document.documentElement.scrollWidth")).isLessThanOrEqualTo(375);
	}

	@Test
	void theSearchResultsShowEachRoomsNameTypeAndDetails() {
		logIn(DANA_ID, DANA_EMAIL);

		searchFor("2027-02-22", "10:00", "12:00", "8");

		// M1 is Yossi's then, and M2 has 6 chairs.
		assertThat(search().getByText("5 חדרים פנויים")).isVisible();
		Locator w1 = resultRow(search(), "W1 · מרחב סדנאי");
		assertThat(w1).containsText("חדר 1-102 · עד 20 משתתפים");
		assertThat(resultRow(search(), "M1")).hasCount(0);
		assertThat(w1.getByText("מקרן, מיקרופון, מצלמה")).isHidden();

		w1.getByText("פרטי החדר").click();

		assertThat(w1.getByText("מקרן, מיקרופון, מצלמה")).isVisible();
		assertThat(w1).containsText("העברת סדנאות, עבודת צוות וקבוצות, קורסים ייחודיים");
	}

	@Test
	void bookingANamedRoomSaysItsName() {
		logIn(DANA_ID, DANA_EMAIL);
		searchFor("2026-12-14", "10:00", "12:00", "8");

		button(resultRow(search(), "W1 · מרחב סדנאי"), "שריון חדר 1-102").click();

		assertThat(search().getByRole(AriaRole.STATUS)).hasText("החדר W1 (1-102) שוריין ל-14/12/2026, 10:00–12:00");
	}

	@Test
	void noFreeRoomListsTheTakenRoomByName() {
		logIn(DANA_ID, DANA_EMAIL);

		// Only W1 has room for 16, and Yossi has it then.
		searchFor("2027-02-23", "10:00", "11:00", "16");

		Locator taken = search().getByRole(AriaRole.LIST, new Locator.GetByRoleOptions().setName("חדרים תפוסים שמתאימים"))
				.getByRole(AriaRole.LISTITEM);
		assertThat(taken).hasCount(1);
		assertThat(taken).containsText("W1 · מרחב סדנאי");
		assertThat(taken).containsText("חדר 1-102 · תפוס בזמן הזה · עד 20 משתתפים");

		button(taken, "רשימת המתנה לחדר 1-102").click();

		Locator waitlist = panel("רשימת המתנה");
		assertThat(field(waitlist, "בניין")).hasValue("1");
		assertThat(field(waitlist, "חדר")).hasValue("102");

		button(waitlist, "הצטרפות לרשימת ההמתנה").click();

		assertThat(waitlist.getByRole(AriaRole.STATUS)).hasText("נוספת לרשימת ההמתנה לחדר W1 (1-102) ב-23/02/2027, 10:00–11:00");
	}

	@Test
	void myBookingsShowEachRoomsName() {
		logIn(YOSSI_ID, YOSSI_EMAIL);

		openTab("השריונים שלי");

		Locator mine = panel("השריונים שלי");
		Locator m1 = resultRow(mine, "M1 · חדר ישיבות גדול");
		assertThat(m1).containsText("חדר 1-103 · 22/02/2027, 10:00–12:00 · 8 משתתפים");
		assertThat(resultRow(mine, "M2 · חדר ישיבות קטן")).hasCount(1);
		assertThat(resultRow(mine, "W1 · מרחב סדנאי")).hasCount(1);
		assertThat(button(m1, "ביטול השריון לחדר 1-103 ב-22/02/2027, 10:00–12:00")).isVisible();
	}
}
