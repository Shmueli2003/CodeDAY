package com.codeday.rooms.acceptance;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Values that match data/seed/*.json. The seed holds users only; rooms and availability
 * are created by each test through the admin operations, so tests do not depend on each other.
 */
public final class TestData {

    /** The fixed "today" of the application Clock in test mode. */
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    public static final LocalDate DAY = TODAY.plusDays(1);
    public static final LocalDate YESTERDAY = TODAY.minusDays(1);

    public static final String STUDENT1_ID = "111111118";
    public static final String STUDENT1_EMAIL = "dana.levi@campus.ac.il";
    public static final String STUDENT2_ID = "222222226";
    public static final String STUDENT2_EMAIL = "yossi.cohen@campus.ac.il";
    public static final String ADMIN_ID = "333333334";
    public static final String ADMIN_EMAIL = "admin@campus.ac.il";

    public static LocalTime at(int hour) {
        return LocalTime.of(hour, 0);
    }

    private TestData() {
    }
}
