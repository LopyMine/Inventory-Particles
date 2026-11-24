package net.lopymine.ip.editor.field;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.lopymine.ip.client.InventoryParticlesClient;
import org.objectweb.asm.*;

public class OriginalClassFields {

	private static final Map<Class<?>, Optional<Set<String>>> CACHE = new ConcurrentHashMap<>();

	public static boolean isOriginal(Field field) {
		Optional<Set<String>> names = CACHE.computeIfAbsent(field.getDeclaringClass(), OriginalClassFields::read);
		return names.map((set) -> set.contains(field.getName())).orElseGet(() -> field.getName().indexOf('$') == -1);
	}

	private static Optional<Set<String>> read(Class<?> type) {
		ClassLoader loader = type.getClassLoader();
		if (loader == null) {
			return Optional.empty();
		}

		String resource = type.getName().replace('.', '/') + ".class";
		try (InputStream stream = loader.getResourceAsStream(resource)) {
			if (stream == null) {
				return Optional.empty();
			}

			Set<String> names = new HashSet<>();
			new ClassReader(stream).accept(new ClassVisitor(Opcodes.ASM9) {
				@Override
				public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
					names.add(name);
					return null;
				}
			}, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

			return Optional.of(names);
		} catch (Exception e) {
			InventoryParticlesClient.LOGGER.warn("Failed to read original fields of \"{}\", falling back to name checks", type.getName(), e);
			return Optional.empty();
		}
	}

}
