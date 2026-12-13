package com.codeday.rooms.storage;

import java.nio.file.Files;
import java.nio.file.Path;

import com.codeday.rooms.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class DataResetServiceTest {

	@TempDir
	Path root;

	Path seed;
	Path data;
	DataResetService service;

	@BeforeEach
	void setUp() throws Exception {
		seed = Files.createDirectories(root.resolve("seed"));
		data = root.resolve("data");
		Files.writeString(seed.resolve("rooms.json"), "[{\"building\":72,\"number\":101,\"capacity\":4}]");
		Files.writeString(seed.resolve("bookings.json"), "[]");
		service = new DataResetService(new AppProperties(data, seed, false), new StorageLock());
	}

	@Test
	void resetCopiesEverySeedFileIntoTheDataFolder() throws Exception {
		service.reset();

		assertThat(Files.readString(data.resolve("rooms.json"))).isEqualTo(Files.readString(seed.resolve("rooms.json")));
		assertThat(Files.readString(data.resolve("bookings.json"))).isEqualTo("[]");
	}

	@Test
	void resetOverwritesChangedData() throws Exception {
		service.reset();
		Files.writeString(data.resolve("bookings.json"), "[{\"id\":\"changed\"}]");

		service.reset();

		assertThat(Files.readString(data.resolve("bookings.json"))).isEqualTo("[]");
	}

	@Test
	void resetRemovesDataFilesThatHaveNoSeed() throws Exception {
		service.reset();
		Files.writeString(data.resolve("extra.json"), "[1]");

		service.reset();

		assertThat(data.resolve("extra.json")).doesNotExist();
	}

	@Test
	void initializeMissingKeepsExistingDataAndAddsWhatIsMissing() throws Exception {
		Files.createDirectories(data);
		Files.writeString(data.resolve("bookings.json"), "[{\"id\":\"kept\"}]");

		service.initializeMissing();

		assertThat(Files.readString(data.resolve("bookings.json"))).contains("kept");
		assertThat(data.resolve("rooms.json")).exists();
	}
}
