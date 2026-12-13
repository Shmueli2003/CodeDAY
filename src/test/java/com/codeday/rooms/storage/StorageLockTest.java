package com.codeday.rooms.storage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StorageLockTest {

	private final StorageLock lock = new StorageLock();

	@Test
	void returnsTheResultOfTheWork() {
		assertThat(lock.inTransaction(() -> 42)).isEqualTo(42);
	}

	@Test
	void runsOneTransactionAtATime() throws Exception {
		int[] counter = { 0 };
		ExecutorService pool = Executors.newFixedThreadPool(8);
		for (int i = 0; i < 1000; i++) {
			pool.submit(() -> lock.run(() -> {
				int read = counter[0];
				Thread.yield();
				counter[0] = read + 1;
			}));
		}
		pool.shutdown();
		assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

		assertThat(counter[0]).isEqualTo(1000);
	}
}
