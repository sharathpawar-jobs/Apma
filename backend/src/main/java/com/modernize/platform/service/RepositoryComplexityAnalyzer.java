package com.modernize.platform.service;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;
import com.modernize.platform.dto.RepositoryComplexityResult;
import com.modernize.platform.dto.RepositoryComplexityResult.ComplexityFinding;
import com.modernize.platform.dto.RepositoryComplexityResult.ComplexityHotspot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Deterministic, evidence-based 0-100 Repository Complexity Score.
//
// Java source gets real AST-based metrics (JavaParser): per-method cyclomatic
// complexity, nesting-depth-weighted cognitive complexity, long-method/
// long-class detection, and best-effort unused-import detection. Every other
// supported language gets the language-agnostic text-scan checks below
// (TODO/FIXME/HACK markers, commented-out-code heuristic, dead-code-after-
// return heuristic, duplication detection, long-file detection) - by design,
// not an oversight: adding a real AST parser for C#/JS/TS/Python/Go/Ruby/PHP
// is out of scope for this pass (see the plan this was built from).
//
// This is a SECOND, dedicated walk of the repository tree (GitAnalyzerService
// does its own walk for the existing AnalysisResult fields) - a deliberate
// tradeoff of a bit of extra I/O for a one-time pipeline step, in exchange for
// this analyzer being independently testable and not tangled into
// GitAnalyzerService's already-large visitor.
//
// Deterministic here means "no AI involvement" - naming quality and
// architectural/responsibility reasoning are intentionally NOT attempted
// here; that judgment stays with the AI (see AIAssessmentService's
// namingQualityFindings, which is explicitly instructed to reason FROM this
// analyzer's output, never to recompute it).
@Service
@Slf4j
public class RepositoryComplexityAnalyzer {

    private static final Set<String> SCANNABLE_EXTENSIONS = Set.of(
            ".java", ".cs", ".ts", ".tsx", ".js", ".jsx", ".py", ".go", ".rb", ".php");

    private static final int LONG_METHOD_LINES = 60;
    private static final int LONG_CLASS_LINES = 400;
    private static final int LONG_FILE_LINES = 500;
    private static final int DEEP_NESTING_THRESHOLD = 4;
    private static final int DUPLICATE_WINDOW_LINES = 8;
    private static final int DUPLICATE_BLOCK_LIMIT = 50;
    private static final int HOTSPOT_LIMIT = 10;

    private static final Pattern TODO_MARKER = Pattern.compile("(?://|#)\\s*(TODO|FIXME|HACK)\\b", Pattern.CASE_INSENSITIVE);
    // A comment line whose stripped content looks like real code (ends with
    // `;`/`{`/`}`, or contains an assignment/call) rather than prose - a
    // heuristic, not a guarantee (a comment that happens to end with a
    // semicolon in prose would false-positive; accepted tradeoff for a
    // dependency-free check).
    private static final Pattern COMMENTED_CODE_LINE = Pattern.compile(
            "^\\s*(?://|#)\\s*[\\w.]+\\s*[(=].*[;{}]\\s*$");
    private static final Pattern RETURN_OR_THROW = Pattern.compile("^\\s*(return|throw)\\b.*;\\s*$");
    private static final Pattern CLOSING_OR_CASE_LINE = Pattern.compile("^\\s*(}|case\\b|default\\s*:|else\\b).*");
    private static final Pattern BRANCH_KEYWORD = Pattern.compile(
            "\\b(if|else\\s+if|for|while|case|catch)\\b|&&|\\|\\|");

    public RepositoryComplexityResult analyze(Path repoPath, int dependencyRiskScore) {
        List<ComplexityFinding> findings = new ArrayList<>();
        Map<String, FileMetrics> fileMetrics = new LinkedHashMap<>();
        Map<String, List<String>> duplicateWindows = new HashMap<>();
        long[] totalScannedLines = {0};

        try {
            Files.walkFileTree(repoPath, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    String dirName = dir.getFileName() != null ? dir.getFileName().toString() : "";
                    if (dirName.startsWith(".") || dirName.equals("target") || dirName.equals("build")
                            || dirName.equals("node_modules") || dirName.equals("dist") || dirName.equals("vendor")) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String fileName = file.getFileName().toString();
                    String extension = extensionOf(fileName);
                    if (!SCANNABLE_EXTENSIONS.contains(extension)) {
                        return FileVisitResult.CONTINUE;
                    }

                    String relativePath = repoPath.relativize(file).toString().replace('\\', '/');
                    try {
                        String content = Files.readString(file, StandardCharsets.UTF_8);
                        String[] lines = content.split("\n", -1);
                        totalScannedLines[0] += lines.length;

                        FileMetrics metrics = new FileMetrics(relativePath, lines.length);
                        scanTextHeuristics(relativePath, lines, findings, metrics);
                        collectDuplicateWindows(relativePath, lines, duplicateWindows);

                        if (".java".equals(extension)) {
                            analyzeJavaAst(relativePath, content, findings, metrics);
                        } else {
                            analyzeGenericBranching(lines, metrics);
                        }

                        fileMetrics.put(relativePath, metrics);
                    } catch (IOException | RuntimeException e) {
                        // Unreadable or unparseable file - skip it rather than fail the
                        // whole analysis over one file (matches GitAnalyzerService's own
                        // "skip unreadable files" precedent).
                        log.debug("Skipping {} during complexity analysis: {}", relativePath, e.getMessage());
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            log.warn("Repository complexity walk failed for {}: {}", repoPath, e.getMessage());
        }

        double duplicatePercent = computeDuplicationPercent(duplicateWindows, findings, totalScannedLines[0]);

        return buildResult(fileMetrics, findings, duplicatePercent, dependencyRiskScore);
    }

    // ---- Per-file accumulator ------------------------------------------------

    private static class FileMetrics {
        final String relativePath;
        final int lineCount;
        final List<Integer> methodCyclomaticComplexities = new ArrayList<>();
        final List<Integer> methodNestingDepths = new ArrayList<>();
        int longMethodCount = 0;
        int longClassCount = 0;
        int unusedImportCount = 0;
        int todoCount = 0;
        int commentedCodeCount = 0;
        int deadCodeCount = 0;
        // Non-Java proxy signal (see analyzeGenericBranching) - not combined
        // with methodCyclomaticComplexities, kept separate so the composite
        // score's cyclomatic component can tell Java-AST-derived numbers
        // apart from the coarser cross-language proxy.
        Integer genericBranchDensityPer100Lines = null;
        Integer genericMaxIndentDepth = null;

        FileMetrics(String relativePath, int lineCount) {
            this.relativePath = relativePath;
            this.lineCount = lineCount;
        }
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot).toLowerCase() : "";
    }

    // ---- Language-agnostic text-scan checks (every scannable file) ----------

    private void scanTextHeuristics(String relativePath, String[] lines, List<ComplexityFinding> findings, FileMetrics metrics) {
        if (lines.length > LONG_FILE_LINES) {
            findings.add(new ComplexityFinding("LONG_CLASS", "CODE_SMELL", relativePath, null,
                    "File is " + lines.length + " lines long (threshold: " + LONG_FILE_LINES + ")",
                    "Consider splitting this file into smaller, more focused units."));
        }

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            Matcher todoMatcher = TODO_MARKER.matcher(line);
            if (todoMatcher.find()) {
                metrics.todoCount++;
                findings.add(new ComplexityFinding("TODO_MARKER", "RECOMMENDATION", relativePath, i + 1,
                        todoMatcher.group(1).toUpperCase() + " marker left in source",
                        "Resolve or track this in a backlog item before modernizing this area."));
            }
            if (COMMENTED_CODE_LINE.matcher(line).matches()) {
                metrics.commentedCodeCount++;
                findings.add(new ComplexityFinding("COMMENTED_CODE", "CODE_SMELL", relativePath, i + 1,
                        "Line looks like commented-out code rather than a prose comment",
                        "Remove dead commented-out code, or restore it if still needed - source control already has history."));
            }
            if (RETURN_OR_THROW.matcher(line).matches()) {
                String next = nextNonBlankLine(lines, i + 1);
                if (next != null && !CLOSING_OR_CASE_LINE.matcher(next).matches()) {
                    metrics.deadCodeCount++;
                    findings.add(new ComplexityFinding("DEAD_CODE", "WARNING", relativePath, i + 2,
                            "Code follows a return/throw statement in the same block and may be unreachable",
                            "Verify this code is reachable; remove it if not."));
                }
            }
        }
    }

    private String nextNonBlankLine(String[] lines, int fromIndex) {
        for (int i = fromIndex; i < lines.length; i++) {
            if (!lines[i].isBlank()) return lines[i];
        }
        return null;
    }

    // ---- Duplication detection (line-window hashing, language-agnostic) -----

    private void collectDuplicateWindows(String relativePath, String[] lines, Map<String, List<String>> duplicateWindows) {
        if (lines.length < DUPLICATE_WINDOW_LINES) return;
        for (int i = 0; i <= lines.length - DUPLICATE_WINDOW_LINES; i++) {
            StringBuilder window = new StringBuilder();
            int nonBlank = 0;
            for (int j = i; j < i + DUPLICATE_WINDOW_LINES; j++) {
                String normalized = lines[j].strip();
                if (!normalized.isEmpty()) nonBlank++;
                window.append(normalized).append('\n');
            }
            // Skip mostly-blank windows (boilerplate spacing, not real duplication).
            if (nonBlank < DUPLICATE_WINDOW_LINES / 2) continue;
            String key = Integer.toString(window.toString().hashCode());
            duplicateWindows.computeIfAbsent(key, k -> new ArrayList<>()).add(relativePath + ":" + (i + 1));
        }
    }

    private double computeDuplicationPercent(Map<String, List<String>> duplicateWindows, List<ComplexityFinding> findings, long totalScannedLines) {
        List<Map.Entry<String, List<String>>> duplicated = duplicateWindows.entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .sorted((a, b) -> b.getValue().size() - a.getValue().size())
                .limit(DUPLICATE_BLOCK_LIMIT)
                .toList();

        long duplicateLineCount = (long) duplicated.size() * DUPLICATE_WINDOW_LINES;
        for (var entry : duplicated) {
            List<String> locations = entry.getValue();
            String first = locations.get(0);
            String file = first.substring(0, first.lastIndexOf(':'));
            int line = Integer.parseInt(first.substring(first.lastIndexOf(':') + 1));
            findings.add(new ComplexityFinding("DUPLICATION", "CODE_SMELL", file, line,
                    "A " + DUPLICATE_WINDOW_LINES + "-line block also appears in " + (locations.size() - 1)
                            + " other location(s): " + String.join(", ", locations.subList(1, Math.min(locations.size(), 4))),
                    "Extract the shared logic into a common method/module."));
        }
        if (totalScannedLines == 0) return 0.0;
        return Math.min(100.0, (duplicateLineCount * 100.0) / totalScannedLines);
    }

    // ---- Java AST-based checks (JavaParser) ----------------------------------

    private void analyzeJavaAst(String relativePath, String content, List<ComplexityFinding> findings, FileMetrics metrics) {
        CompilationUnit cu;
        try {
            cu = StaticJavaParser.parse(content);
        } catch (RuntimeException e) {
            // Legacy/unusual syntax that JavaParser's default language level
            // can't parse - skip AST analysis for this file rather than fail
            // the whole run. The text-scan checks above still ran.
            log.debug("JavaParser could not parse {}: {}", relativePath, e.getMessage());
            return;
        }

        for (ClassOrInterfaceDeclaration cls : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            int lineSpan = lineSpan(cls);
            if (lineSpan > LONG_CLASS_LINES) {
                metrics.longClassCount++;
                findings.add(new ComplexityFinding("LONG_CLASS", "CODE_SMELL", relativePath,
                        cls.getBegin().map(p -> p.line).orElse(null),
                        "Class \"" + cls.getNameAsString() + "\" is " + lineSpan + " lines long (threshold: " + LONG_CLASS_LINES + ")",
                        "Split responsibilities into smaller, more focused classes."));
            }
        }

        for (MethodDeclaration method : cu.findAll(MethodDeclaration.class)) {
            int cc = cyclomaticComplexity(method);
            metrics.methodCyclomaticComplexities.add(cc);

            NestingDepthVisitor nesting = new NestingDepthVisitor();
            method.accept(nesting, null);
            metrics.methodNestingDepths.add(nesting.maxDepth);

            int lineSpan = lineSpan(method);
            Integer line = method.getBegin().map(p -> p.line).orElse(null);

            if (lineSpan > LONG_METHOD_LINES) {
                metrics.longMethodCount++;
                findings.add(new ComplexityFinding("LONG_METHOD", "CODE_SMELL", relativePath, line,
                        "Method \"" + method.getNameAsString() + "\" is " + lineSpan + " lines long (threshold: " + LONG_METHOD_LINES + ")",
                        "Extract smaller, single-purpose methods."));
            }
            if (nesting.maxDepth > DEEP_NESTING_THRESHOLD) {
                findings.add(new ComplexityFinding("DEEP_NESTING", "WARNING", relativePath, line,
                        "Method \"" + method.getNameAsString() + "\" has " + nesting.maxDepth
                                + " levels of nested control flow (threshold: " + DEEP_NESTING_THRESHOLD + ")",
                        "Use early returns/guard clauses or extract nested blocks into their own methods."));
            }
            if (cc > 10) {
                findings.add(new ComplexityFinding("HIGH_CYCLOMATIC_COMPLEXITY",
                        cc > 20 ? "ERROR" : "WARNING", relativePath, line,
                        "Method \"" + method.getNameAsString() + "\" has cyclomatic complexity " + cc,
                        "Simplify branching logic or split into smaller methods; aim for complexity under 10."));
            }
        }

        for (ImportDeclaration imp : cu.getImports()) {
            if (imp.isAsterisk() || imp.isStatic()) continue; // too error-prone to check via text-scan
            String simpleName = imp.getName().getIdentifier();
            if (countWholeWordOccurrences(content, simpleName) <= 1) {
                metrics.unusedImportCount++;
                findings.add(new ComplexityFinding("UNUSED_IMPORT", "WARNING", relativePath,
                        imp.getBegin().map(p -> p.line).orElse(null),
                        "Import \"" + imp.getNameAsString() + "\" does not appear to be referenced elsewhere in this file",
                        "Remove the unused import."));
            }
        }
    }

    private int lineSpan(Node node) {
        if (node.getBegin().isEmpty() || node.getEnd().isEmpty()) return 0;
        return node.getEnd().get().line - node.getBegin().get().line + 1;
    }

    private int cyclomaticComplexity(MethodDeclaration method) {
        int cc = 1;
        cc += method.findAll(IfStmt.class).size();
        cc += method.findAll(ForStmt.class).size();
        cc += method.findAll(ForEachStmt.class).size();
        cc += method.findAll(WhileStmt.class).size();
        cc += method.findAll(DoStmt.class).size();
        cc += method.findAll(CatchClause.class).size();
        cc += method.findAll(SwitchEntry.class).size();
        cc += method.findAll(ConditionalExpr.class).size();
        cc += (int) method.findAll(BinaryExpr.class).stream()
                .filter(b -> b.getOperator() == BinaryExpr.Operator.AND || b.getOperator() == BinaryExpr.Operator.OR)
                .count();
        return cc;
    }

    private long countWholeWordOccurrences(String content, String word) {
        Matcher m = Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(content);
        long count = 0;
        while (m.find()) count++;
        return count;
    }

    // Tracks control-flow nesting depth for cognitive-complexity purposes -
    // each branch/loop/try/switch node visited increments depth for its
    // subtree and decrements on the way back out, so maxDepth reflects true
    // nesting, not a flat count of branch nodes.
    private static class NestingDepthVisitor extends VoidVisitorAdapter<Void> {
        int currentDepth = 0;
        int maxDepth = 0;

        private void nested(Runnable visitChildren) {
            currentDepth++;
            maxDepth = Math.max(maxDepth, currentDepth);
            visitChildren.run();
            currentDepth--;
        }

        @Override public void visit(IfStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
        @Override public void visit(ForStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
        @Override public void visit(ForEachStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
        @Override public void visit(WhileStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
        @Override public void visit(DoStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
        @Override public void visit(TryStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
        @Override public void visit(SwitchStmt n, Void arg) { nested(() -> super.visit(n, arg)); }
    }

    // ---- Non-Java proxy (coarser, but keeps every language contributing to
    // the composite score rather than only Java repositories getting a real
    // cyclomatic/cognitive number) ---------------------------------------------

    private void analyzeGenericBranching(String[] lines, FileMetrics metrics) {
        int branchHits = 0;
        int maxIndent = 0;
        for (String line : lines) {
            Matcher m = BRANCH_KEYWORD.matcher(line);
            while (m.find()) branchHits++;
            int indent = 0;
            while (indent < line.length() && (line.charAt(indent) == ' ' || line.charAt(indent) == '\t')) indent++;
            // Treat 2 spaces (or 1 tab) as one indent level - a rough but
            // workable cross-language approximation.
            int level = indent / 2;
            if (!line.isBlank()) maxIndent = Math.max(maxIndent, level);
        }
        metrics.genericBranchDensityPer100Lines = lines.length == 0 ? 0 : (int) Math.round((branchHits * 100.0) / lines.length);
        metrics.genericMaxIndentDepth = maxIndent;
    }

    // ---- Composite scoring ----------------------------------------------------

    private RepositoryComplexityResult buildResult(Map<String, FileMetrics> fileMetrics, List<ComplexityFinding> findings,
                                                     double duplicatePercent, int dependencyRiskScore) {
        List<Integer> allCyclomatic = fileMetrics.values().stream()
                .flatMap(f -> f.methodCyclomaticComplexities.stream()).toList();
        List<Integer> allNesting = fileMetrics.values().stream()
                .flatMap(f -> f.methodNestingDepths.stream()).toList();

        double avgCyclomatic;
        double avgNesting;
        if (!allCyclomatic.isEmpty()) {
            avgCyclomatic = allCyclomatic.stream().mapToInt(Integer::intValue).average().orElse(1.0);
            avgNesting = allNesting.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        } else {
            // No Java methods found anywhere in the repo - fall back to the
            // cross-language branch-density/indent-depth proxy so non-Java
            // repositories still get a genuine (if coarser) score instead of
            // a hardcoded default.
            avgCyclomatic = fileMetrics.values().stream()
                    .map(f -> f.genericBranchDensityPer100Lines).filter(Objects::nonNull)
                    .mapToInt(Integer::intValue).average().orElse(0.0) / 5.0 + 1.0;
            avgNesting = fileMetrics.values().stream()
                    .map(f -> f.genericMaxIndentDepth).filter(Objects::nonNull)
                    .mapToInt(Integer::intValue).average().orElse(0.0);
        }

        int totalFiles = fileMetrics.size();
        long longMethodTotal = fileMetrics.values().stream().mapToLong(f -> f.longMethodCount).sum();
        long longClassTotal = fileMetrics.values().stream().mapToLong(f -> f.longClassCount).sum();
        long totalMethods = Math.max(1, allCyclomatic.size());
        double oversizedRatio = Math.min(1.0, ((double) (longMethodTotal + longClassTotal))
                / Math.max(1, totalMethods + totalFiles));

        long totalTodoMarkers = fileMetrics.values().stream().mapToLong(f -> f.todoCount).sum();
        long totalLines = fileMetrics.values().stream().mapToLong(f -> f.lineCount).sum();
        double todoPerKloc = totalLines == 0 ? 0 : (totalTodoMarkers * 1000.0) / totalLines;

        // Each component normalized to 0-100; thresholds documented inline so
        // the "why 100" for each is transparent, not a magic number.
        double cyclomaticScore = Math.min(100.0, (avgCyclomatic / 15.0) * 100.0); // avg CC 15+ => 100
        double cognitiveScore = Math.min(100.0, (avgNesting / 6.0) * 100.0); // avg nesting depth 6+ => 100
        double duplicationScore = duplicatePercent; // already 0-100
        double couplingScore = Math.max(0, Math.min(100, dependencyRiskScore)); // reuse existing 0-100 risk score
        double densityScore = oversizedRatio * 100.0;
        double techDebtScore = Math.min(100.0, (todoPerKloc / 10.0) * 100.0); // 10+ markers/KLOC => 100

        Map<String, Double> weights = new LinkedHashMap<>();
        weights.put("cyclomaticComplexity", 0.25);
        weights.put("cognitiveComplexity", 0.20);
        weights.put("duplication", 0.15);
        weights.put("couplingDependencyRisk", 0.15);
        weights.put("locFileDensity", 0.15);
        weights.put("technicalDebtDensity", 0.10);

        Map<String, Double> componentScores = new LinkedHashMap<>();
        componentScores.put("cyclomaticComplexity", round(cyclomaticScore));
        componentScores.put("cognitiveComplexity", round(cognitiveScore));
        componentScores.put("duplication", round(duplicationScore));
        componentScores.put("couplingDependencyRisk", round(couplingScore));
        componentScores.put("locFileDensity", round(densityScore));
        componentScores.put("technicalDebtDensity", round(techDebtScore));

        double composite = weights.entrySet().stream()
                .mapToDouble(e -> componentScores.get(e.getKey()) * e.getValue())
                .sum();
        composite = Math.max(0, Math.min(100, composite));

        String band = composite <= 25 ? "LOW" : composite <= 50 ? "MEDIUM" : composite <= 75 ? "HIGH" : "VERY_HIGH";

        List<ComplexityHotspot> hotspots = buildHotspots(fileMetrics, findings);

        // Cap findings returned - a huge legacy repo could otherwise produce
        // thousands of TODO/duplication findings that would bloat the API
        // response; hotspots above already surface the worst offenders.
        List<ComplexityFinding> cappedFindings = findings.size() > 500 ? findings.subList(0, 500) : findings;

        return new RepositoryComplexityResult(round(composite), band, weights, componentScores, cappedFindings, hotspots);
    }

    private List<ComplexityHotspot> buildHotspots(Map<String, FileMetrics> fileMetrics, List<ComplexityFinding> findings) {
        Map<String, Long> findingsPerFile = new HashMap<>();
        Map<String, String> worstIssuePerFile = new HashMap<>();
        Map<String, String> worstSeverityPerFile = new HashMap<>();
        for (ComplexityFinding f : findings) {
            findingsPerFile.merge(f.file(), 1L, Long::sum);
            String currentSeverity = worstSeverityPerFile.get(f.file());
            if (currentSeverity == null || severityRank(f.severity()) > severityRank(currentSeverity)) {
                worstSeverityPerFile.put(f.file(), f.severity());
                worstIssuePerFile.put(f.file(), f.description());
            }
        }

        return fileMetrics.values().stream()
                .map(fm -> {
                    long issueCount = findingsPerFile.getOrDefault(fm.relativePath, 0L);
                    double avgCc = fm.methodCyclomaticComplexities.isEmpty() ? 0
                            : fm.methodCyclomaticComplexities.stream().mapToInt(Integer::intValue).average().orElse(0);
                    double fileScore = Math.min(100, issueCount * 8 + avgCc * 3 + (fm.lineCount / 20.0));
                    return new ComplexityHotspot(
                            fm.relativePath,
                            round(fileScore),
                            worstIssuePerFile.getOrDefault(fm.relativePath, fm.lineCount > LONG_FILE_LINES ? "Large file" : "Elevated complexity"),
                            worstSeverityPerFile.getOrDefault(fm.relativePath, "CODE_SMELL"),
                            "Higher-risk to safely refactor or containerize without test coverage around this file first.",
                            issueCount > 0 ? "Address the findings listed for this file before modernizing it." : "Add test coverage before modifying."
                    );
                })
                .filter(h -> h.complexityScore() > 0)
                .sorted(Comparator.comparingDouble(ComplexityHotspot::complexityScore).reversed())
                .limit(HOTSPOT_LIMIT)
                .toList();
    }

    private int severityRank(String severity) {
        return switch (severity) {
            case "ERROR" -> 3;
            case "WARNING" -> 2;
            case "CODE_SMELL" -> 1;
            default -> 0;
        };
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
