package net.lopymine.ip.element.mod.spawner;

import com.google.common.collect.*;
import java.io.*;
import java.util.Arrays;
import lombok.Getter;
import net.minecraft.util.RandomSource;

public final class SpawnAreaMask {

	private static final int WORD_BITS = 64;
	private static final Interner<SpawnAreaMask> POOL = Interners.newWeakInterner();

	public static final SpawnAreaMask EMPTY = new SpawnAreaMask(0, 0, new long[0]);

	@Getter
	private final int width;
	@Getter
	private final int height;
	@Getter
	private final int size;
	private final long[] words;
	private final int hash;

	private SpawnAreaMask(int width, int height, long[] words) {
		int size = 0;
		for (long word : words) {
			size += Long.bitCount(word);
		}
		this.width  = width;
		this.height = height;
		this.size   = size;
		this.words  = words;
		this.hash   = 31 * (31 * width + height) + Arrays.hashCode(words);
	}

	private static SpawnAreaMask share(int width, int height, long[] words) {
		SpawnAreaMask mask = new SpawnAreaMask(width, height, words);
		return mask.isEmpty() ? EMPTY : POOL.intern(mask);
	}

	private static int getWordsCount(int width, int height) {
		return (width * height + WORD_BITS - 1) / WORD_BITS;
	}

	public boolean isEmpty() {
		return this.size == 0;
	}

	public boolean contains(int x, int y) {
		if (x < 0 || y < 0 || x >= this.width || y >= this.height) {
			return false;
		}
		int index = y * this.width + x;
		return (this.words[index / WORD_BITS] & (1L << index)) != 0;
	}

	public int getRandomIndex(RandomSource random) {
		return this.getIndex(random.nextInt(this.size));
	}

	public int getIndex(int number) {
		int left = number;
		for (int i = 0; i < this.words.length; i++) {
			long word = this.words[i];
			int count = Long.bitCount(word);
			if (left >= count) {
				left -= count;
				continue;
			}
			for (; left > 0; left--) {
				word &= word - 1;
			}
			return i * WORD_BITS + Long.numberOfTrailingZeros(word);
		}
		throw new IndexOutOfBoundsException("Pixel number %s is out of mask with %s pixels".formatted(number, this.size));
	}

	public int getX(int index) {
		return index % this.width;
	}

	public int getY(int index) {
		return index / this.width;
	}

	public void write(DataOutput output) throws IOException {
		output.writeInt(this.width);
		output.writeInt(this.height);
		for (long word : this.words) {
			output.writeLong(word);
		}
	}

	public static SpawnAreaMask read(DataInput input) throws IOException {
		int width = input.readInt();
		int height = input.readInt();
		int maxSize = 16384;
		if (width < 0 || height < 0 || width > maxSize || height > maxSize) {
			throw new IOException("Invalid spawn area mask size: %sx%s".formatted(width, height));
		}
		long[] words = new long[getWordsCount(width, height)];
		for (int i = 0; i < words.length; i++) {
			words[i] = input.readLong();
		}
		return share(width, height, words);
	}

	@Override
	public boolean equals(Object object) {
		if (this == object) {
			return true;
		}
		return object instanceof SpawnAreaMask mask && this.hash == mask.hash && this.width == mask.width && this.height == mask.height && Arrays.equals(this.words, mask.words);
	}

	@Override
	public int hashCode() {
		return this.hash;
	}

	public static class Builder {

		private int width;
		private int height;
		private long[] words = new long[0];

		public void add(int x, int y, int width, int height) {
			if (this.words.length == 0) {
				this.width  = width;
				this.height = height;
				this.words  = new long[getWordsCount(width, height)];
			}
			int index = y * this.width + x;
			this.words[index / WORD_BITS] |= 1L << index;
		}

		public SpawnAreaMask build() {
			return share(this.width, this.height, this.words);
		}
	}
}
