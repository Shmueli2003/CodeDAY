package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Story 2: book a free room and get a confirmation. */
@Tag("pending")
class BookRoomAcceptanceTest extends AcceptanceTestBase {

    @BeforeEach
    void room() {
        givenAvailableRoom(1, 101, 4, DAY, at(8), at(18));
    }

    @Test
    void studentBooksFreeRoomAndSeesIt() {
        Result<String> r = bridge.book(student1, 1, 101, DAY, at(10), at(12), 3);
        assertThat(r.ok()).isTrue();
        assertThat(r.value()).isNotBlank();
        assertThat(bridge.myBookings(student1).value())
                .extracting(BookingView::id, BookingView::status)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(r.value(), "ACTIVE"));
    }

    @Test
    void overlappingBookingIsRejectedAndLeavesNoTrace() {
        givenBooking(student1, 1, 101, DAY, at(10), at(12), 2);
        assertThat(bridge.book(student2, 1, 101, DAY, at(11), at(13), 2).errorCode())
                .isEqualTo(ErrorCodes.OVERLAP);
        assertThat(bridge.myBookings(student2).value()).isEmpty();
    }

    @Test
    void adjacentBookingIsAllowed() {
        givenBooking(student1, 1, 101, DAY, at(10), at(12), 2);
        assertThat(bridge.book(student2, 1, 101, DAY, at(12), at(14), 2).ok()).isTrue();
    }

    @Test
    void moreParticipantsThanCapacityIsRejected() {
        assertThat(bridge.book(student1, 1, 101, DAY, at(10), at(12), 5).errorCode())
                .isEqualTo(ErrorCodes.CAPACITY);
    }

    @Test
    void bookingOutsideAvailabilityIsRejected() {
        assertThat(bridge.book(student1, 1, 101, DAY, at(17), at(19), 2).errorCode())
                .isEqualTo(ErrorCodes.NOT_AVAILABLE);
    }

    @Test
    void unknownRoomIsNotFound() {
        assertThat(bridge.book(student1, 9, 999, DAY, at(10), at(12), 2).errorCode())
                .isEqualTo(ErrorCodes.NOT_FOUND);
    }

    @Test
    void pastDateZeroParticipantsAndReversedRangeAreInvalid() {
        assertThat(bridge.book(student1, 1, 101, YESTERDAY, at(10), at(12), 2).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
        assertThat(bridge.book(student1, 1, 101, DAY, at(10), at(12), 0).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
        assertThat(bridge.book(student1, 1, 101, DAY, at(12), at(10), 2).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
    }

    @Test
    void adminCannotBook() {
        assertThat(bridge.book(admin, 1, 101, DAY, at(10), at(12), 2).errorCode())
                .isEqualTo(ErrorCodes.FORBIDDEN);
    }

    @Test
    void validationOrderCapacityBeforeOverlap() {
        givenBooking(student1, 1, 101, DAY, at(10), at(12), 2);
        assertThat(bridge.book(student2, 1, 101, DAY, at(10), at(12), 5).errorCode())
                .isEqualTo(ErrorCodes.CAPACITY);
    }

    @Test
    void concurrentRequestsForSameSlotYieldExactlyOneBooking() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        Callable<Result<String>> s1 = () -> { start.await(); return bridge.book(student1, 1, 101, DAY, at(10), at(12), 2); };
        Callable<Result<String>> s2 = () -> { start.await(); return bridge.book(student2, 1, 101, DAY, at(10), at(12), 2); };
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Result<String>> f1 = pool.submit(s1);
            Future<Result<String>> f2 = pool.submit(s2);
            start.countDown();
            List<Result<String>> results = List.of(f1.get(), f2.get());
            assertThat(results).filteredOn(Result::ok).hasSize(1);
            assertThat(results).filteredOn(r -> !r.ok())
                    .extracting(Result::errorCode).containsExactly(ErrorCodes.OVERLAP);
        } finally {
            pool.shutdownNow();
        }
    }
}
