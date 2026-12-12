package net.lopymine.ip.editor;

import java.io.IOException;
import java.nio.file.*;

public record FileStamp(Path file, long modified) {

	public static FileStamp of(Path file) {
		return new FileStamp(file, getModified(file));
	}

	public boolean isChangedExternally(Path current) {
		return this.file.equals(current) && getModified(current) != this.modified;
	}

	private static long getModified(Path file) {
		try {
			return Files.exists(file) ? Files.getLastModifiedTime(file).toMillis() : -1L;
		} catch (IOException e) {
			return -1L;
		}
	}
}
