package com.codeday.rooms.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.codeday.rooms.config.JsonConfig;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class JsonFileStoreTest {

	record Sample(String name, LocalDate date, LocalTime from) {
	}

	@TempDir
	Path dir;

	private final JsonMapper mapper = JsonConfig.mapper();

	private JsonFileStore<Sample> store(Path file) {
		return new JsonFileStore<>(file, Sample.class, mapper);
	}

	@Test
	void missingFileReadsAsEmptyList() {
		assertThat(store(dir.resolve("none.json")).readAll()).isEmpty();
	}

	@Test
	void writtenItemsAreReadBack() {
		JsonFileStore<Sample> store = store(dir.resolve("samples.json"));
		List<Sample> items = List.of(
				new Sample("a", LocalDate.of(2027, 1, 10), LocalTime.of(10, 0)),
				new Sample("b", LocalDate.of(2027, 1, 11), LocalTime.of(14, 30)));

		store.writeAll(items);

		assertThat(store.readAll()).containsExactlyElementsOf(items);
	}

	@Test
	void datesAndTimesAreStoredAsReadableText() throws Exception {
		Path file = dir.resolve("samples.json");
		store(file).writeAll(List.of(new Sample("a", LocalDate.of(2027, 1, 10), LocalTime.of(10, 0))));

		String json = Files.readString(file);

		assertThat(json).contains("\"2027-01-10\"").contains("\"10:00\"");
	}

	@Test
	void writeReplacesTheFileAndLeavesNoTemporaryFiles() throws Exception {
		Path file = dir.resolve("samples.json");
		JsonFileStore<Sample> store = store(file);
		store.writeAll(List.of(new Sample("old", null, null)));

		store.writeAll(List.of(new Sample("new", null, null)));

		assertThat(store.readAll()).extracting(Sample::name).containsExactly("new");
		try (var files = Files.list(dir)) {
			assertThat(files).containsExactly(file);
		}
	}

	@Test
	void writeCreatesMissingFolders() {
		Path file = dir.resolve("nested/data/samples.json");

		store(file).writeAll(List.of(new Sample("a", null, null)));

		assertThat(file).exists();
	}
}
