package net.osslabz.loggazer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** AWT kills the native macOS app on JDK 24+ (oracle/graal#13272), so no main class may reference it. */
class NoAwtTest {

    private static final String AWT_PACKAGE = "java/awt/";

    @Test
    void mainClassesDoNotReferenceAwt() throws IOException, URISyntaxException {

        Path classesDir = Path.of(LogGazerApp.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());

        List<Path> classFiles;
        try (Stream<Path> files = Files.walk(classesDir)) {
            classFiles =
                    files.filter(file -> file.toString().endsWith(".class")).toList();
        }

        // Run from a jar, classesDir is no directory of classes and the scan would pass on nothing.
        assertTrue(
                classFiles.contains(
                        classesDir.resolve(LogGazerApp.class.getName().replace('.', '/') + ".class")),
                "LogGazerApp.class was not among the scanned files in " + classesDir);

        List<String> offenders = classFiles.stream()
                .filter(NoAwtTest::referencesAwt)
                .map(file -> classesDir.relativize(file).toString())
                .sorted()
                .toList();

        assertEquals(List.of(), offenders);
    }

    private static boolean referencesAwt(Path classFile) {
        try {
            return new String(Files.readAllBytes(classFile), StandardCharsets.ISO_8859_1).contains(AWT_PACKAGE);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + classFile, e);
        }
    }
}
