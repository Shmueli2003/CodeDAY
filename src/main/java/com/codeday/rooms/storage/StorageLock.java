package com.codeday.rooms.storage;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

/**
 * Serializes every change to the data files.
 *
 * <p>A service that changes data does all of its reading, checking and writing
 * inside one transaction. Two requests that arrive together (for example two
 * bookings of the same room and time) therefore run one after the other, and
 * the second sees the first one's booking.
 */
@Component
public class StorageLock {

	private final ReentrantLock lock = new ReentrantLock(true);

	public <T> T inTransaction(Supplier<T> work) {
		lock.lock();
		try {
			return work.get();
		}
		finally {
			lock.unlock();
		}
	}

	public void run(Runnable work) {
		inTransaction(() -> {
			work.run();
			return null;
		});
	}
}
