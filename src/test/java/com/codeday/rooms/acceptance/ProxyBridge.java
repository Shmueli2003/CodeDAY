package com.codeday.rooms.acceptance;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Delegates to the real bridge when one is set; otherwise every operation fails
 * with NOT_IMPLEMENTED, so acceptance tests stay red until the feature exists.
 */
public class ProxyBridge implements Bridge {

    private Bridge real;

    public void setReal(Bridge real) {
        this.real = real;
    }

    @Override
    public void reset() {
        if (real != null) {
            real.reset();
        }
    }

    @Override
    public Result<String> login(String idNumber, String email) {
        return real != null ? real.login(idNumber, email) : notImplemented();
    }

    @Override
    public Result<String> addRoom(String token, int building, int room, int capacity) {
        return real != null ? real.addRoom(token, building, room, capacity) : notImplemented();
    }

    @Override
    public Result<Void> setAvailability(String token, int building, int room,
                                        LocalDate date, LocalTime from, LocalTime to) {
        return real != null ? real.setAvailability(token, building, room, date, from, to) : notImplemented();
    }

    @Override
    public Result<List<RoomRef>> findFreeRooms(String token, LocalDate date,
                                               LocalTime from, LocalTime to, int participants) {
        return real != null ? real.findFreeRooms(token, date, from, to, participants) : notImplemented();
    }

    @Override
    public Result<String> book(String token, int building, int room, LocalDate date,
                               LocalTime from, LocalTime to, int participants) {
        return real != null ? real.book(token, building, room, date, from, to, participants) : notImplemented();
    }

    @Override
    public Result<List<BookingView>> myBookings(String token) {
        return real != null ? real.myBookings(token) : notImplemented();
    }

    @Override
    public Result<Void> cancel(String token, String bookingId) {
        return real != null ? real.cancel(token, bookingId) : notImplemented();
    }

    @Override
    public Result<Void> joinWaitlist(String token, int building, int room,
                                     LocalDate date, LocalTime from, LocalTime to) {
        return real != null ? real.joinWaitlist(token, building, room, date, from, to) : notImplemented();
    }

    @Override
    public Result<List<String>> notifications(String token) {
        return real != null ? real.notifications(token) : notImplemented();
    }

    private static <T> Result<T> notImplemented() {
        return Result.failure(ErrorCodes.NOT_IMPLEMENTED);
    }
}
