package com.codeday.rooms.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps a list of records in one JSON file.
 *
 * <p>A write goes to a temporary file in the same folder, which then replaces
 * the real file in one move. A reader therefore sees either the old content or
 * the new content, never a half-written file.
 */
public class JsonFileStore<T> {

	private final Path file;
	private final JsonMapper mapper;
	private final JavaType listType;

	public JsonFileStore(Path file, Class<T> type, JsonMapper mapper) {
		this.file = file;
		this.mapper = mapper;
		this.listType = mapper.getTypeFactory().constructCollectionType(List.class, type);
	}

	public Path file() {
		return file;
	}

	public List<T> readAll() {
		if (!Files.exists(file)) {
			return List.of();
		}
		try {
			byte[] content = Files.readAllBytes(file);
			if (content.length == 0) {
				return List.of();
			}
			return mapper.readValue(content, listType);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot read " + file, e);
		}
	}

	public void writeAll(List<T> items) {
		try {
			Path folder = file.toAbsolutePath().getParent();
			Files.createDirectories(folder);
			Path temp = Files.createTempFile(folder, file.getFileName().toString(), ".tmp");
			try {
				Files.write(temp, mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(items));
				moveIntoPlace(temp);
			}
			finally {
				Files.deleteIfExists(temp);
			}
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot write " + file, e);
		}
	}

	private void moveIntoPlace(Path temp) throws IOException {
		try {
			Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (AtomicMoveNotSupportedException e) {
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
