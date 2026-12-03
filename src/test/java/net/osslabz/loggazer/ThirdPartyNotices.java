package net.osslabz.loggazer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Reads the dependency list and the NOTICE file so tests can check that they agree. */
final class ThirdPartyNotices {

    private static final Pattern ARTIFACT_LINE = Pattern.compile("^\\s*([^:\\s]+:[^:\\s]+):[^:\\s]+:.*");

    private static final Pattern LICENSE_TEXT_LINE =
            Pattern.compile("^\\s*License text:\\s*(\\S+)\\s*$", Pattern.MULTILINE);

    private ThirdPartyNotices() {}

    static List<String> readDependencyList(Path file) throws IOException {
        try {
            return Files.readAllLines(file);
        } catch (NoSuchFileException e) {
            throw new IllegalStateException(
                    file + " is missing, it is written by dependency:list. Run mvn generate-test-resources.", e);
        }
    }

    static Set<String> runtimeArtifacts(List<String> dependencyListLines) {
        Set<String> artifacts = new TreeSet<>();
        for (String line : dependencyListLines) {
            Matcher matcher = ARTIFACT_LINE.matcher(line);
            if (matcher.matches()) {
                artifacts.add(matcher.group(1));
            }
        }
        return artifacts;
    }

    static List<String> missingFromNotice(Set<String> artifacts, String notice) {
        return artifacts.stream()
                .filter(artifact -> !notice.contains(artifact))
                .sorted()
                .toList();
    }

    static List<String> referencedLicenseFiles(String notice) {
        Matcher matcher = LICENSE_TEXT_LINE.matcher(notice);
        return matcher.results().map(result -> result.group(1)).toList();
    }

    /** NOTICE writes paths with '/', so compare these with walked paths, not their string forms. */
    static Set<Path> referencedLicensePaths(String notice) {
        return referencedLicenseFiles(notice).stream().map(Path::of).collect(Collectors.toSet());
    }
}
