package net.osslabz.loggazer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThirdPartyNoticesTest {

    private static final Path REPO_ROOT = Path.of("");

    private static final Path LICENSES_DIR = REPO_ROOT.resolve("licenses");

    private static final Path RUNTIME_LICENSES_DIR = LICENSES_DIR.resolve("runtime");

    @Test
    void parsesArtifactLines() {
        List<String> lines = List.of(
                "The following files have been resolved:",
                "   org.slf4j:slf4j-api:jar:2.0.20:compile -- module org.slf4j",
                "");

        assertEquals(Set.of("org.slf4j:slf4j-api"), ThirdPartyNotices.runtimeArtifacts(lines));
    }

    @Test
    void classifierVariantsCountOnce() {
        List<String> lines = List.of(
                "   org.openjfx:javafx-base:jar:21.0.12:compile -- module javafx.baseEmpty [auto]",
                "   org.openjfx:javafx-base:jar:linux:21.0.12:compile -- module javafx.base");

        assertEquals(Set.of("org.openjfx:javafx-base"), ThirdPartyNotices.runtimeArtifacts(lines));
    }

    @Test
    void reportsMissingArtifact() {
        assertEquals(List.of("d.e:f"), ThirdPartyNotices.missingFromNotice(Set.of("a.b:c", "d.e:f"), "Thing (a.b:c)"));
    }

    @Test
    void referencedLicensePathsMatchPathsBuiltFromComponents() {
        String notice = "  License text: licenses/Apache-2.0.txt\n  License text: licenses/runtime\n";

        assertEquals(
                Set.of(Path.of("licenses", "Apache-2.0.txt"), Path.of("licenses", "runtime")),
                ThirdPartyNotices.referencedLicensePaths(notice));
    }

    @Test
    void noticeListsEveryRuntimeDependency() throws IOException {
        Set<String> artifacts = ThirdPartyNotices.runtimeArtifacts(
                ThirdPartyNotices.readDependencyList(Path.of("target", "runtime-dependencies.txt")));

        assertFalse(artifacts.isEmpty(), "No artifacts parsed from target/runtime-dependencies.txt");
        List<String> missing = ThirdPartyNotices.missingFromNotice(artifacts, readNotice());

        assertTrue(missing.isEmpty(), "NOTICE does not list these runtime dependencies: " + missing);
    }

    @Test
    void failsClearlyWithoutDependencyList(@TempDir Path tempDir) {
        IllegalStateException e = assertThrows(
                IllegalStateException.class,
                () -> ThirdPartyNotices.readDependencyList(tempDir.resolve("runtime-dependencies.txt")));

        assertTrue(e.getMessage().contains("mvn generate-test-resources"), e.getMessage());
    }

    @Test
    void everyReferencedLicenseFileExists() throws IOException {
        List<String> referenced = ThirdPartyNotices.referencedLicenseFiles(readNotice());

        assertFalse(referenced.isEmpty(), "NOTICE references no license files");
        List<String> missing = referenced.stream()
                .filter(file -> !Files.exists(REPO_ROOT.resolve(file)))
                .toList();
        assertTrue(missing.isEmpty(), "NOTICE references license files that do not exist: " + missing);
    }

    @Test
    void everyLicenseFileIsReferenced() throws IOException {
        Set<Path> referenced = ThirdPartyNotices.referencedLicensePaths(readNotice());

        List<String> unreferenced;
        try (Stream<Path> files = Files.walk(LICENSES_DIR)) {
            unreferenced = files.filter(Files::isRegularFile)
                    .filter(file -> !file.startsWith(RUNTIME_LICENSES_DIR))
                    .map(REPO_ROOT::relativize)
                    .filter(file -> !referenced.contains(file))
                    .map(Path::toString)
                    .sorted()
                    .collect(Collectors.toList());
        }

        assertTrue(unreferenced.isEmpty(), "License files not referenced from NOTICE: " + unreferenced);
        assertTrue(referenced.contains(Path.of("licenses", "runtime")), "NOTICE does not reference licenses/runtime");
    }

    private static String readNotice() throws IOException {
        return Files.readString(REPO_ROOT.resolve("NOTICE"), StandardCharsets.UTF_8);
    }
}
