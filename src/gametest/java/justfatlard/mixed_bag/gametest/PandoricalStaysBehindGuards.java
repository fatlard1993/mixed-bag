package justfatlard.mixed_bag.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import justfatlard.mixed_bag.Main;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Only {@code MixingScreen} names Pandorical's types, as {@code Main.PANDORICAL} promises, so a
 * server without Pandorical never loads one.
 *
 * <p>Pandorical is only suggested, but every run of these tests has it installed, so nothing here can
 * watch the mod run without it; mc-smoke's third part loads it with no Pandorical, but only reaches
 * startup and a world. A call into Pandorical written in any other class would throw the first time
 * a player got there on a server without it. A class's own bytes say which classes it names, so
 * that is read here instead. Reaching {@code MixingScreen} is still guarded by hand, behind the flag.
 */
public final class PandoricalStaysBehindGuards implements FabricClientGameTest {
	private static final byte[] PANDORICAL = "justfatlard/pandorical/".getBytes(StandardCharsets.UTF_8);

	@Override
	public void runTest(ClientGameTestContext context) {
		List<Path> roots = new ArrayList<>(FabricLoader.getInstance().getModContainer("mixed-bag-justfatlard")
			.orElseThrow(() -> new AssertionError("mixed-bag-justfatlard is not loaded: the test is testing nothing"))
			.getRootPaths());
		// In a development run the container's root is the resources folder; the classes are compiled beside it.
		roots.add(classesOf(Main.class));

		int scanned = 0;
		int guarded = 0;
		List<String> loose = new ArrayList<>();
		for (Path root : roots) {
			try (Stream<Path> files = Files.walk(root)) {
				for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".class"))::iterator) {
					scanned++;
					if (!names(Files.readAllBytes(file))) continue;
					String name = file.getFileName().toString();
					if (name.equals("MixingScreen.class") || name.startsWith("MixingScreen$")) guarded++;
					else loose.add(root.relativize(file).toString());
				}
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		// Either would mean the walk missed the classes, and the check below would pass on nothing.
		if (scanned == 0) throw new AssertionError("no classes found under " + roots);
		if (guarded == 0) throw new AssertionError("MixingScreen does not name Pandorical: the scan is not reading what it should");
		if (!loose.isEmpty()) {
			throw new AssertionError("these name Pandorical's types outside MixingScreen, and throw on a server without it"
				+ " the first time they reach that code; move the call into MixingScreen, reached behind"
				+ " Main.PANDORICAL: " + loose);
		}
	}

	private static Path classesOf(Class<?> type) {
		try {
			return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
		} catch (URISyntaxException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean names(byte[] bytes) {
		outer:
		for (int i = 0; i <= bytes.length - PANDORICAL.length; i++) {
			for (int j = 0; j < PANDORICAL.length; j++) {
				if (bytes[i + j] != PANDORICAL[j]) continue outer;
			}
			return true;
		}
		return false;
	}
}
