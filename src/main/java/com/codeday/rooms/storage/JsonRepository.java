package com.codeday.rooms.storage;

import java.util.List;

import com.codeday.rooms.config.AppProperties;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base for the repositories: one JSON file per entity in the data folder.
 *
 * <p>Every call reads or writes the file, so a reset is seen at once and the
 * data survives a restart. A service that changes data wraps its read, its
 * checks and its save in {@link StorageLock#inTransaction}.
 */
public abstract class JsonRepository<T> {

	private final JsonFileStore<T> store;

	protected JsonRepository(AppProperties properties, JsonMapper mapper, String fileName, Class<T> type) {
		this.store = new JsonFileStore<>(properties.dataDir().resolve(fileName), type, mapper);
	}

	public List<T> findAll() {
		return store.readAll();
	}

	public void saveAll(List<T> items) {
		store.writeAll(items);
	}
}
