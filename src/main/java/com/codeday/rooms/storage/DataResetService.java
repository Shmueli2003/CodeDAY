package com.codeday.rooms.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.codeday.rooms.config.AppProperties;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/**
 * Puts the data folder into a known state: a copy of the seed folder.
 */
@Component
public class DataResetService implements InitializingBean {

	private final Path dataDir;
	private final Path seedDir;
	private final StorageLock lock;

	public DataResetService(AppProperties properties, StorageLock lock) {
		this.dataDir = properties.dataDir();
		this.seedDir = properties.seedDir();
		this.lock = lock;
	}

	/** On startup, a fresh clone gets its data files from the seed. */
	@Override
	public void afterPropertiesSet() {
		initializeMissing();
	}

	/** Makes the data folder equal to the seed folder. */
	public void reset() {
		lock.run(() -> {
			List<Path> seeds = seedFiles();
			Set<String> seedNames = seeds.stream().map(p -> p.getFileName().toString()).collect(Collectors.toSet());
			for (Path existing : jsonFiles(dataDir)) {
				if (!seedNames.contains(existing.getFileName().toString())) {
					delete(existing);
				}
			}
			for (Path seed : seeds) {
				copy(seed, dataDir.resolve(seed.getFileName().toString()));
			}
		});
	}

	/** Copies only the seed files whose data file does not exist yet. */
	public void initializeMissing() {
		lock.run(() -> {
			for (Path seed : seedFiles()) {
				Path target = dataDir.resolve(seed.getFileName().toString());
				if (!Files.exists(target)) {
					copy(seed, target);
				}
			}
		});
	}

	private List<Path> seedFiles() {
		return jsonFiles(seedDir);
	}

	private static List<Path> jsonFiles(Path folder) {
		if (!Files.isDirectory(folder)) {
			return List.of();
		}
		try (Stream<Path> files = Files.list(folder)) {
			return files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json")).toList();
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot list " + folder, e);
		}
	}

	private static void copy(Path from, Path to) {
		try {
			Files.createDirectories(to.toAbsolutePath().getParent());
			Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot copy " + from + " to " + to, e);
		}
	}

	private static void delete(Path file) {
		try {
			Files.deleteIfExists(file);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot delete " + file, e);
		}
	}
}
