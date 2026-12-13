package com.codeday.rooms.acceptance;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * The only way acceptance tests talk to the system.
 * Time ranges are half-open [from, to).
 */
public interface Bridge {

    /** Restores the data files to the known seed state. */
    void reset();

    /** ok -> an opaque token for the user; UNAUTHENTICATED if id and email do not match one record. */
    Result<String> login(String idNumber, String email);

    /** Admin only. ok -> room id "building-room". */
    Result<String> addRoom(String token, int building, int room, int capacity);

    /** Admin only. */
    Result<Void> setAvailability(String token, int building, int room,
                                 LocalDate date, LocalTime from, LocalTime to);

    /** Rooms sorted by building, then room. */
    Result<List<RoomRef>> findFreeRooms(String token, LocalDate date,
                                        LocalTime from, LocalTime to, int participants);

    /** Student only. ok -> booking id. */
    Result<String> book(String token, int building, int room, LocalDate date,
                        LocalTime from, LocalTime to, int participants);

    /** All of the user's bookings, including cancelled ones, sorted by date and time. */
    Result<List<BookingView>> myBookings(String token);

    Result<Void> cancel(String token, String bookingId);

    /** Story 4. INVALID if the range is actually free. */
    Result<Void> joinWaitlist(String token, int building, int room,
                              LocalDate date, LocalTime from, LocalTime to);

    Result<List<String>> notifications(String token);
}
