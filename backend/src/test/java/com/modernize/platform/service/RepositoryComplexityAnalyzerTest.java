package com.modernize.platform.service;

import com.modernize.platform.dto.RepositoryComplexityResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Verifies RepositoryComplexityAnalyzer against real synthetic source files
// (not mocks) - the whole point of this analyzer is that its numbers are
// genuinely computed from the file content, so the test fixtures are
// deliberately written to trip each specific detector.
class RepositoryComplexityAnalyzerTest {

    private final RepositoryComplexityAnalyzer analyzer = new RepositoryComplexityAnalyzer();

    @Test
    void analyze_deeplyNestedHighComplexityMethod_isFlaggedAndScoresNonTrivially(@TempDir Path repo) throws IOException {
        writeFile(repo, "Deep.java", """
                package example;
                import java.util.List; // never referenced below - should be flagged unused

                public class Deep {
                    public int classify(int a, int b, int c, int d, int e) {
                        if (a > 0) {
                            if (b > 0) {
                                if (c > 0) {
                                    if (d > 0) {
                                        if (e > 0) {
                                            return 1;
                                        } else {
                                            return 2;
                                        }
                                    }
                                }
                            }
                        }
                        for (int i = 0; i < a; i++) {
                            if (i % 2 == 0 && b > 0) {
                                switch (i) {
                                    case 1: return 3;
                                    case 2: return 4;
                                    default: return 5;
                                }
                            }
                        }
                        // TODO: revisit this branching, it's a mess
                        return 0;
                    }
                }
                """);

        RepositoryComplexityResult result = analyzer.analyze(repo, 20);

        assertThat(result.repositoryComplexityScore()).isBetween(0.0, 100.0);
        assertThat(result.band()).isIn("LOW", "MEDIUM", "HIGH", "VERY_HIGH");
        assertThat(result.weights().values().stream().mapToDouble(Double::doubleValue).sum()).isEqualTo(1.0, org.assertj.core.data.Offset.offset(0.001));

        List<String> categories = result.findings().stream().map(f -> f.category()).toList();
        assertThat(categories).contains("DEEP_NESTING", "UNUSED_IMPORT", "TODO_MARKER");
        // 5-deep if-nesting plus a for/switch/&& should push cyclomatic complexity well past the "high" threshold.
        assertThat(categories).contains("HIGH_CYCLOMATIC_COMPLEXITY");
    }

    @Test
    void analyze_duplicatedBlockAcrossTwoFiles_isDetected(@TempDir Path repo) throws IOException {
        String sharedBlock = """
                public void process() {
                    validateInput();
                    loadConfiguration();
                    connectToDatabase();
                    executeBusinessLogic();
                    persistResults();
                    sendNotification();
                    cleanupResources();
                    logCompletion();
                }
                """;
        writeFile(repo, "A.java", "public class A {\n" + sharedBlock + "}\n");
        writeFile(repo, "B.java", "public class B {\n" + sharedBlock + "}\n");

        RepositoryComplexityResult result = analyzer.analyze(repo, 0);

        assertThat(result.findings()).anySatisfy(f -> assertThat(f.category()).isEqualTo("DUPLICATION"));
        assertThat(result.componentScores().get("duplication")).isGreaterThan(0.0);
    }

    @Test
    void analyze_simpleCleanRepository_scoresLow(@TempDir Path repo) throws IOException {
        writeFile(repo, "Simple.java", """
                package example;

                public class Simple {
                    public int add(int a, int b) {
                        return a + b;
                    }
                }
                """);

        RepositoryComplexityResult result = analyzer.analyze(repo, 0);

        assertThat(result.repositoryComplexityScore()).isLessThan(30.0);
        assertThat(result.band()).isIn("LOW", "MEDIUM");
    }

    @Test
    void analyze_nonJavaRepository_stillProducesAScore(@TempDir Path repo) throws IOException {
        writeFile(repo, "app.py", """
                def handler(event):
                    if event.get('type') == 'a':
                        if event.get('sub') == 'x':
                            return 1
                    return 0
                """);

        RepositoryComplexityResult result = analyzer.analyze(repo, 10);

        assertThat(result.repositoryComplexityScore()).isBetween(0.0, 100.0);
    }

    private void writeFile(Path repo, String name, String content) throws IOException {
        Files.writeString(repo.resolve(name), content);
    }
}
