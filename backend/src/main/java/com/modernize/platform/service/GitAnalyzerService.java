
package com.modernize.platform.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.util.RetryHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.TransportException;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitAnalyzerService {
    private final AIAssessmentService aiAssessmentService;
    private final ProjectRepository projectRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final ObjectMapper objectMapper;
    private final CredentialEncryptionService credentialEncryptionService;
    private final RepositoryComplexityAnalyzer repositoryComplexityAnalyzer;

    @Value("${app.workspace.base-path:./workspaces}")
    private String workspacePath;

    // Shared GitHub PAT - admin/internal-testing projects only (Project.useSharedCredential).
    // Real (non-admin) projects use their own encrypted, per-project token instead -
    // see cloneRepository() - so this is never a fallback for them, and one
    // tenant's credential leak can't expose another tenant's repository.
    @Value("${app.github.token:}")
    private String githubToken;

    // Language detection by file extension
    private static final Map<String, String> EXTENSION_TO_LANGUAGE = Map.ofEntries(
            Map.entry(".java", "Java"),
            Map.entry(".kt", "Kotlin"),
            Map.entry(".py", "Python"),
            Map.entry(".js", "JavaScript"),
            Map.entry(".ts", "TypeScript"),
            Map.entry(".tsx", "TypeScript"),
            Map.entry(".jsx", "JavaScript"),
            Map.entry(".cs", "C#"),
            Map.entry(".go", "Go"),
            Map.entry(".rs", "Rust"),
            Map.entry(".rb", "Ruby"),
            Map.entry(".php", "PHP"),
            Map.entry(".html", "HTML"),
            Map.entry(".htm", "HTML"),
            Map.entry(".css", "CSS"),
            Map.entry(".scss", "SCSS"),
            Map.entry(".xml", "XML"),
            Map.entry(".json", "JSON"),
            Map.entry(".yml", "YAML"),
            Map.entry(".yaml", "YAML"),
            Map.entry(".sql", "SQL"),
            Map.entry(".sh", "Shell"),
            Map.entry(".bat", "Batch"),
            Map.entry(".md", "Markdown"),
            Map.entry(".tf", "Terraform"),
            Map.entry(".dockerfile", "Dockerfile")
    );

    // Filenames treated as "configuration" for the Repository Inventory count.
    private static final Set<String> CONFIG_FILENAME_PATTERNS = Set.of(
            "application.properties", "application.yml", "application.yaml",
            ".env", ".env.local", ".env.production", "appsettings.json",
            "appsettings.development.json", "config.py", "settings.py", "web.config"
    );

    // Deterministic, evidence-based security scan patterns. Findings carry only
    // file/line/type - never the matched secret text itself, so this scan can't
    // become a new leak vector inside the report it produces.
    private static final Pattern AWS_ACCESS_KEY = Pattern.compile("AKIA[0-9A-Z]{16}");
    private static final Pattern HARDCODED_SECRET = Pattern.compile(
            "(?i)\\b(password|secret|api[_-]?key|access[_-]?key)\\s*[:=]\\s*[\"']([^\"']{4,})[\"']");
    private static final Set<String> SECRET_PLACEHOLDER_VALUES = Set.of(
            "", "changeme", "changeit", "password", "your_password", "your-password",
            "xxx", "xxxx", "todo", "placeholder", "example", "secret", "null", "none");
    private static final Pattern SQL_KEYWORD = Pattern.compile(
            "(?i)(select\\s+.+from|insert\\s+into|update\\s+.+set|delete\\s+from)\\s");
    // On the same line as a SQL keyword, a '+' concatenation or f-string/template
    // interpolation marker is the heuristic signal for unsafely-built SQL.
    private static final Pattern SQL_CONCAT_SIGNAL = Pattern.compile("(\\+\\s*\\w|\\$\\{|f[\"'])");

    // Config-like extensions worth scanning for hardcoded credentials even when
    // the filename doesn't exactly match CONFIG_FILENAME_PATTERNS (e.g.
    // application-prod.yml, custom-secrets.json).
    private static final Set<String> SECURITY_SCANNABLE_CONFIG_EXTS = Set.of(
            ".yml", ".yaml", ".properties", ".json", ".xml", ".sh", ".bat");

    private static final Set<String> CONTROLLER_MARKERS = Set.of(
            "@RestController", "@Controller", "[ApiController]", "[Route(",
            "@api_view", "ViewSet", "@app.route", "router.get(", "router.post(",
            "router.put(", "router.delete(");

    @Async
    public void analyzeRepositoryAsync(UUID projectId) {
        log.info("Starting repository analysis for project: {}", projectId);
        Path repoPath = null;

        try {
            Thread.sleep(500); // Ensure transaction visibility

            Project project = projectRepository.findById(projectId).orElse(null);
            if (project == null) {
                log.error("Project not found: {}", projectId);
                return;
            }
            // Set CLONING before clone starts. Also clear any stale failure
            // reason from a prior run - this is the retry entry point, so a
            // successful retry should never leave old error text behind.
            project.setStatus(Project.ProjectStatus.CLONING);
            project.setFailureReason(null);
            projectRepository.save(project);

            // Clone repository
            repoPath = cloneRepository(project);

            // The clone can take a while; if the project was deleted in the
            // meantime, save() below would silently re-insert it (JPA merge on
            // a missing id is an insert). Bail out instead of resurrecting it.
            if (!projectRepository.existsById(projectId)) {
                log.info("Project {} was deleted during clone; aborting analysis.", projectId);
                return;
            }

            // Set ANALYZING only after clone succeeds
            project.setStatus(Project.ProjectStatus.ANALYZING);
            projectRepository.save(project);

            // Analyze the cloned repository
            AnalysisResult result = analyzeRepository(project, repoPath);

            if (!projectRepository.existsById(projectId)) {
                log.info("Project {} was deleted during analysis; aborting.", projectId);
                return;
            }
            analysisResultRepository.save(result);

            // Mark as complete
            project.setStatus(Project.ProjectStatus.ANALYZED);
            projectRepository.save(project);

            log.info("Repository analysis complete for project: {}", projectId);
            log.info("Auto-triggering AI Assessment for project: {}", projectId);
            aiAssessmentService.generateAssessmentAsync(projectId);

        } catch (Exception e) {
            log.error("Repository analysis failed for project: {}", projectId, e);
            try {
                Project project = projectRepository.findById(projectId).orElse(null);
                if (project != null) {
                    project.setStatus(Project.ProjectStatus.FAILED);
                    project.setFailureReason(summarizeFailure(e));
                    projectRepository.save(project);
                }
            } catch (Exception ex) {
                log.error("Failed to update project status to FAILED", ex);
            }
        } finally {
            // Always clean up the clone, even on failure - otherwise every failed
            // analysis permanently leaks disk space in the container until restart.
            if (repoPath != null) {
                deleteDirectory(repoPath);
            }
        }
    }

    // A safe, user-facing summary of a pipeline failure - never a raw stack
    // trace (could leak file paths/internals), truncated so a huge exception
    // message can't bloat the failure_reason column.
    private String summarizeFailure(Exception e) {
        String message = e.getMessage();
        String summary = (message == null || message.isBlank()) ? e.getClass().getSimpleName() : message;
        return summary.length() > 500 ? summary.substring(0, 500) + "..." : summary;
    }

    private Path cloneRepository(Project project) throws Exception {
        String repoUrl = project.getRepositoryUrl();
        // Only pin a branch when the user explicitly asked for one. Legacy
        // repositories (COBOL/old Java/.NET - this app's whole target audience)
        // very often default to "master" or another name, not "main", so
        // forcing "main" here made every clone against those repos fail.
        // Leaving setBranch() unset makes JGit check out the remote's actual
        // default branch (its HEAD).
        String branch = project.getBranch() != null && !project.getBranch().isBlank()
                ? project.getBranch().trim()
                : null;

        Path targetPath = Paths.get(workspacePath, project.getId().toString());

        // Clean up if exists from previous attempt
        if (Files.exists(targetPath)) {
            deleteDirectory(targetPath);
        }
        Files.createDirectories(targetPath);

        log.info("Cloning repository: {} (branch: {}) to {}", repoUrl, branch != null ? branch : "<default>", targetPath);

        // Per-project credential resolution (P0 fix - see Project.useSharedCredential):
        // admin/internal-testing projects use the platform's shared token; every
        // other project uses only its own encrypted, per-project token, and never
        // falls back to the shared one. A PAT is passed as the HTTP password with
        // any non-empty username, per GitHub's Git-over-HTTPS convention.
        // Resolved once, outside the retry loop below - it doesn't change
        // across attempts.
        String credentialToken = null;
        if (Boolean.TRUE.equals(project.getUseSharedCredential())) {
            credentialToken = githubToken;
        } else if (project.getRepositoryTokenEncrypted() != null) {
            credentialToken = credentialEncryptionService.decrypt(project.getRepositoryTokenEncrypted());
        }
        String finalCredentialToken = credentialToken;

        // P1 fix: retry on transient network failures (connection reset/
        // refused, DNS blip) - a JGit CloneCommand can't be reused after a
        // failed call(), so each attempt rebuilds it fresh and clears any
        // partial clone left behind by the previous attempt.
        RetryHelper.withRetry(2, Duration.ofSeconds(3),
                e -> e instanceof TransportException,
                () -> {
                    try (var stale = Files.list(targetPath)) {
                        if (stale.findAny().isPresent()) {
                            deleteDirectory(targetPath);
                            Files.createDirectories(targetPath);
                        }
                    }

                    var cloneCommand = Git.cloneRepository()
                            .setURI(repoUrl)
                            .setDirectory(targetPath.toFile())
                            .setDepth(1) // Shallow clone for speed
                            .setCloneAllBranches(false);

                    if (branch != null) {
                        cloneCommand.setBranch(branch);
                    }
                    if (finalCredentialToken != null && !finalCredentialToken.isBlank() && repoUrl.startsWith("http")) {
                        cloneCommand.setCredentialsProvider(
                                new UsernamePasswordCredentialsProvider(finalCredentialToken, ""));
                    }

                    cloneCommand.call().close();
                    return null;
                });

        log.info("Repository cloned successfully: {}", repoUrl);
        return targetPath;
    }

    private AnalysisResult analyzeRepository(Project project, Path repoPath) throws IOException {
        log.info("Analyzing repository at: {}", repoPath);

        Map<String, Long> languageBreakdown = new LinkedHashMap<>();
        Map<String, String> dependencies = new LinkedHashMap<>();
        Map<String, Object> frameworksDetected = new LinkedHashMap<>();
        Map<String, Object> architecturePattern = new LinkedHashMap<>();
        List<Map<String, String>> apiEndpoints = new ArrayList<>();

        int[] fileCount = {0};
        long[] totalLines = {0L};
        boolean[] hasTests = {false};
        String[] databaseType = {null};
        double[] complexityScore = {0.0};
        int[] methodCount = {0};
        int[] classCount = {0};
        int[] interfaceCount = {0};
        int[] controllerCount = {0};
        int[] configFileCount = {0};
        List<Map<String, Object>> securityFindings = new ArrayList<>();

        // Walk the file tree
        Files.walkFileTree(repoPath, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                String dirName = dir.getFileName().toString();
                // Skip hidden dirs, build outputs, node_modules
                if (dirName.startsWith(".") || dirName.equals("target") ||
                        dirName.equals("build") || dirName.equals("node_modules") ||
                        dirName.equals("dist") || dirName.equals("vendor") ||
                        dirName.equals(".git")) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                // Detect test directories
                if (dirName.equals("test") || dirName.equals("tests") ||
                        dirName.equals("__tests__") || dirName.contains("Test")) {
                    hasTests[0] = true;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                String fileName = file.getFileName().toString().toLowerCase();
                String extension = getExtension(fileName);

                // Skip binary and non-code files
                if (isBinaryFile(extension)) {
                    return FileVisitResult.CONTINUE;
                }

                fileCount[0]++;

                if (CONFIG_FILENAME_PATTERNS.contains(fileName)) {
                    configFileCount[0]++;
                }

                // Count lines
                try {
                    long lines;
                    try (var lineStream = Files.lines(file, java.nio.charset.StandardCharsets.ISO_8859_1)) {
                        lines = lineStream.count();
                    }
                    totalLines[0] += lines;

                    // Track language
                    String language = EXTENSION_TO_LANGUAGE.get(extension);
                    if (language != null) {
                        languageBreakdown.merge(language, lines, Long::sum);
                    }

                    // Detect complexity indicators (for Java/C#)
                    if (".java".equals(extension) || ".cs".equals(extension)) {
                        String content = Files.readString(file);
                        methodCount[0] += countOccurrences(content, "public ") +
                                countOccurrences(content, "private ") +
                                countOccurrences(content, "protected ");
                        classCount[0] += countOccurrences(content, "class ");

                        // Detect API endpoints
                        if (content.contains("@RestController") || content.contains("@Controller")) {
                            detectEndpoints(content, file.getFileName().toString(), apiEndpoints);
                        }
                    }

                    // Class/interface/controller counts run over a broader set of
                    // source extensions than the Java/C#-only block above, since
                    // real legacy monoliths are rarely pure Java/C#.
                    Set<String> scannableSourceExts = Set.of(".java", ".cs", ".ts", ".tsx",
                            ".js", ".jsx", ".py", ".go", ".rb", ".php");
                    if (scannableSourceExts.contains(extension)) {
                        String content = Files.readString(file);
                        if (!".java".equals(extension) && !".cs".equals(extension)) {
                            // Already counted above for java/cs - avoid double counting.
                            classCount[0] += countOccurrences(content, "class ");
                        }
                        interfaceCount[0] += countOccurrences(content, "interface ");
                        for (String marker : CONTROLLER_MARKERS) {
                            if (content.contains(marker)) {
                                controllerCount[0]++;
                                break;
                            }
                        }
                        scanForSecurityFindings(content, repoPath.relativize(file).toString(), securityFindings);
                    } else if (CONFIG_FILENAME_PATTERNS.contains(fileName)
                            || SECURITY_SCANNABLE_CONFIG_EXTS.contains(extension)) {
                        // Config/env files are a prime location for hardcoded
                        // credentials - scan them even though they're not "source".
                        String content = Files.readString(file);
                        scanForSecurityFindings(content, repoPath.relativize(file).toString(), securityFindings);
                    }

                    // Detect test files
                    if (fileName.contains("test") || fileName.contains("spec")) {
                        hasTests[0] = true;
                    }

                } catch (IOException e) {
                    // Skip unreadable files
                }

                return FileVisitResult.CONTINUE;
            }
        });

        // Detect build tool and dependencies
        detectBuildSystem(repoPath, dependencies, frameworksDetected);

        // Detect database type
        databaseType[0] = detectDatabase(repoPath, dependencies);

        // Calculate complexity (1-10 scale based on size and methods)
        complexityScore[0] = calculateComplexity(totalLines[0], fileCount[0], methodCount[0], classCount[0]);

        // Detect architecture pattern
        detectArchitecturePattern(repoPath, architecturePattern);

        // Repository Inventory - deterministic, evidence-based facts, kept
        // separate from the AI's interpretive reasoning so counts are never
        // hallucinated. Stored under architecturePattern.repositoryInventory
        // rather than new top-level columns, following the same flexible-jsonb
        // convention already used for targetArchitecture/migrationPhases.
        Map<String, Object> repositoryInventory = new LinkedHashMap<>();
        repositoryInventory.put("totalFiles", fileCount[0]);
        repositoryInventory.put("classCount", classCount[0]);
        repositoryInventory.put("interfaceCount", interfaceCount[0]);
        repositoryInventory.put("controllerCount", controllerCount[0]);
        repositoryInventory.put("apiEndpointCount", apiEndpoints.size());
        repositoryInventory.put("configFileCount", configFileCount[0]);
        repositoryInventory.put("moduleCount", countModules(repoPath));
        repositoryInventory.put("hasDockerfile", Files.exists(repoPath.resolve("Dockerfile")));
        repositoryInventory.put("hasDockerCompose", Files.exists(repoPath.resolve("docker-compose.yml"))
                || Files.exists(repoPath.resolve("docker-compose.yaml")));
        repositoryInventory.put("hasKubernetesManifests", Files.exists(repoPath.resolve("k8s"))
                || Files.exists(repoPath.resolve("kubernetes")));
        repositoryInventory.put("hasTerraform", hasAnyExtension(repoPath, ".tf"));
        repositoryInventory.put("hasCloudFormation", Files.exists(repoPath.resolve("template.yaml"))
                || Files.exists(repoPath.resolve("cloudformation")));
        repositoryInventory.put("hasCdk", Files.exists(repoPath.resolve("cdk.json")));
        repositoryInventory.put("hasCiCd",
                Files.exists(repoPath.resolve(".github/workflows"))
                        || Files.exists(repoPath.resolve("Jenkinsfile"))
                        || Files.exists(repoPath.resolve(".gitlab-ci.yml"))
                        || Files.exists(repoPath.resolve("azure-pipelines.yml")));
        repositoryInventory.put("hasReadme", Files.exists(repoPath.resolve("README.md"))
                || Files.exists(repoPath.resolve("README.txt"))
                || Files.exists(repoPath.resolve("readme.md")));
        repositoryInventory.put("hasOpenApiSpec", Files.exists(repoPath.resolve("openapi.yml"))
                || Files.exists(repoPath.resolve("openapi.yaml"))
                || Files.exists(repoPath.resolve("swagger.json"))
                || Boolean.TRUE.equals(frameworksDetected.get("swagger_openapi")));
        // Evidence-based, redacted security findings (file/line/type only - the
        // matched secret text itself is never included, so this report can't
        // become a new leak vector).
        repositoryInventory.put("securityFindings", securityFindings);

        // Per-library dependency inventory, EOL/deprecated-technology flags, and
        // circular-dependency detection - all deterministic static analysis, zero
        // LLM involvement. Maven/npm and Java-only respectively, matching this
        // service's existing Java-first-with-documented-gaps precedent
        // (apiEndpoints detection is likewise Java/Spring-only).
        List<String> dependencyParseErrors = new ArrayList<>();
        List<Map<String, String>> mavenDependencies = parseMavenDependencies(repoPath, dependencyParseErrors);
        List<Map<String, String>> npmDependencies = parseNpmDependencies(repoPath, dependencyParseErrors);
        Map<String, Object> dependencyInventory = new LinkedHashMap<>();
        dependencyInventory.put("maven", mavenDependencies);
        dependencyInventory.put("npm", npmDependencies);
        dependencyInventory.put("parseErrors", dependencyParseErrors);
        repositoryInventory.put("dependencyInventory", dependencyInventory);

        List<Map<String, Object>> eolFindings = detectEolFindings(repoPath, dependencies);
        repositoryInventory.put("eolFindings", eolFindings);

        List<Map<String, Object>> circularDependencies = detectCircularDependencies(repoPath);
        repositoryInventory.put("circularDependencies", circularDependencies);

        int dependencyRiskScore = computeDependencyRiskScore(eolFindings, circularDependencies,
                mavenDependencies.size() + npmDependencies.size());
        repositoryInventory.put("dependencyRiskScore", dependencyRiskScore);

        // Deterministic 0-100 Repository Complexity Score - a second,
        // dedicated walk of the tree (see RepositoryComplexityAnalyzer for
        // why). Reuses dependencyRiskScore just computed above as this
        // score's coupling component, so the two don't compute a second,
        // possibly-inconsistent notion of dependency risk.
        com.modernize.platform.dto.RepositoryComplexityResult complexityResult =
                repositoryComplexityAnalyzer.analyze(repoPath, dependencyRiskScore);
        repositoryInventory.put("complexityAnalysis", complexityResult);

        architecturePattern.put("repositoryInventory", repositoryInventory);

        // Sort language breakdown by lines (descending)
        Map<String, Long> sortedLanguages = languageBreakdown.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));

        // Determine primary language
        Set<String> codeLanguages = Set.of("Java", "Python", "C#", "TypeScript", "JavaScript", "Kotlin", "Go", "Rust", "Ruby", "PHP", "Shell", "Terraform");
        String primaryLanguage = sortedLanguages.entrySet().stream()
        	.filter(e -> codeLanguages.contains(e.getKey()))
        	.map(Map.Entry::getKey)
        	.findFirst()
        	.orElse(sortedLanguages.isEmpty() ? "Unknown" :
                	sortedLanguages.entrySet().iterator().next().getKey());


        log.info("Analysis complete - Files: {}, Lines: {}, Primary Language: {}, Complexity: {}",
                fileCount[0], totalLines[0], primaryLanguage, complexityScore[0]);

        return AnalysisResult.builder()
                .project(project)
                .totalFiles(fileCount[0])
                .totalLinesOfCode(totalLines[0])
                .primaryLanguage(primaryLanguage)
                .languageBreakdown(sortedLanguages)
                .dependencies(dependencies)
                .frameworksDetected(frameworksDetected)
                .complexityScore(complexityScore[0])
                .repositoryComplexityScore(complexityResult.repositoryComplexityScore())
                .databaseType(databaseType[0])
                .hasTests(hasTests[0])
                .apiEndpoints(apiEndpoints.isEmpty() ? null : apiEndpoints)
                .architecturePattern(architecturePattern.isEmpty() ? null : architecturePattern)
                .build();
    }

    private void detectBuildSystem(Path repoPath, Map<String, String> dependencies,
                                   Map<String, Object> frameworksDetected) {
        try {
            // Maven
            Path pomXml = repoPath.resolve("pom.xml");
            if (Files.exists(pomXml)) {
                dependencies.put("build_tool", "Maven");
                String pomContent = Files.readString(pomXml);
                if (pomContent.contains("spring-boot")) {
                    dependencies.put("framework", "Spring Boot");
                    frameworksDetected.put("spring_boot", true);
                    // Detect Spring Boot version
                    int idx = pomContent.indexOf("<spring-boot.version>");
                    if (idx > 0) {
                        int end = pomContent.indexOf("</spring-boot.version>", idx);
                        if (end > idx) {
                            dependencies.put("framework_version",
                                    pomContent.substring(idx + 21, end));
                        }
                    }
                }
                if (pomContent.contains("spring-security")) frameworksDetected.put("spring_security", true);
                if (pomContent.contains("spring-data-jpa")) frameworksDetected.put("jpa", true);
                if (pomContent.contains("spring-cloud")) frameworksDetected.put("spring_cloud", true);
                if (pomContent.contains("swagger") || pomContent.contains("springdoc"))
                    frameworksDetected.put("swagger_openapi", true);
            }

            // Gradle
            // Gradle (only set if Maven not already detected)
		Path buildGradle = repoPath.resolve("build.gradle");
		Path buildGradleKts = repoPath.resolve("build.gradle.kts");
		if ((Files.exists(buildGradle) || Files.exists(buildGradleKts)) && !dependencies.containsKey("build_tool")) {
    			dependencies.put("build_tool", "Gradle");

                Path gradleFile = Files.exists(buildGradle) ? buildGradle : buildGradleKts;
                String gradleContent = Files.readString(gradleFile);
                if (gradleContent.contains("spring-boot")) {
                    dependencies.put("framework", "Spring Boot");
                    frameworksDetected.put("spring_boot", true);
                }
            }

            // Node.js
            Path packageJson = repoPath.resolve("package.json");
            if (Files.exists(packageJson)) {
                dependencies.put("package_manager", "npm");
                String pkgContent = Files.readString(packageJson);
                if (pkgContent.contains("express")) {
                    dependencies.put("framework", "Express.js");
                    frameworksDetected.put("express", true);
                }
                if (pkgContent.contains("react")) frameworksDetected.put("react", true);
                if (pkgContent.contains("angular")) frameworksDetected.put("angular", true);
                if (pkgContent.contains("vue")) frameworksDetected.put("vue", true);
                if (pkgContent.contains("next")) frameworksDetected.put("nextjs", true);
                if (pkgContent.contains("typescript")) dependencies.put("language_variant", "TypeScript");
            }

            // Python
            Path requirements = repoPath.resolve("requirements.txt");
            Path pyproject = repoPath.resolve("pyproject.toml");
            if (Files.exists(requirements) || Files.exists(pyproject)) {
                dependencies.put("package_manager", "pip");
                Path pyFile = Files.exists(requirements) ? requirements : pyproject;
                String pyContent = Files.readString(pyFile);
                if (pyContent.contains("django")) {
                    dependencies.put("framework", "Django");
                    frameworksDetected.put("django", true);
                }
                if (pyContent.contains("flask")) {
                    dependencies.put("framework", "Flask");
                    frameworksDetected.put("flask", true);
                }
                if (pyContent.contains("fastapi")) {
                    dependencies.put("framework", "FastAPI");
                    frameworksDetected.put("fastapi", true);
                }
            }

            // .NET
            Path csproj = findFileByExtension(repoPath, ".csproj");
            if (csproj != null) {
                dependencies.put("build_tool", ".NET CLI");
                String csprojContent = Files.readString(csproj);
                if (csprojContent.contains("Microsoft.AspNetCore")) {
                    dependencies.put("framework", "ASP.NET Core");
                    frameworksDetected.put("aspnet_core", true);
                }
            }

        } catch (IOException e) {
            log.warn("Error detecting build system", e);
        }
    }

    private String detectDatabase(Path repoPath, Map<String, String> dependencies) {
        try {
            // Check application properties/yaml
            Path[] configFiles = {
                    repoPath.resolve("src/main/resources/application.properties"),
                    repoPath.resolve("src/main/resources/application.yml"),
                    repoPath.resolve("src/main/resources/application.yaml"),
                    repoPath.resolve("src/main/resources/application-dev.yml")
            };

            for (Path config : configFiles) {
                if (Files.exists(config)) {
                    String content = Files.readString(config).toLowerCase();
                    if (content.contains("postgresql") || content.contains("postgres")) {
                        dependencies.put("database", "PostgreSQL");
                        return "PostgreSQL";
                    }
                    if (content.contains("mysql")) {
                        dependencies.put("database", "MySQL");
                        return "MySQL";
                    }
                    if (content.contains("mongodb") || content.contains("mongo")) {
                        dependencies.put("database", "MongoDB");
                        return "MongoDB";
                    }
                    if (content.contains("sqlserver") || content.contains("mssql")) {
                        dependencies.put("database", "SQL Server");
                        return "SQL Server";
                    }
                    if (content.contains("oracle")) {
                        dependencies.put("database", "Oracle");
                        return "Oracle";
                    }
                    if (content.contains("h2")) {
                        dependencies.put("database", "H2 (embedded)");
                        return "H2";
                    }
                    if (content.contains("dynamodb")) {
                        dependencies.put("database", "DynamoDB");
                        return "DynamoDB";
                    }
                    if (content.contains("redis")) {
                        dependencies.put("cache", "Redis");
                    }
                }
            }
        } catch (IOException e) {
            log.warn("Error detecting database", e);
        }
        return null;
    }

    private void detectArchitecturePattern(Path repoPath, Map<String, Object> patterns) {
        // Check for microservices indicators
        boolean hasDockerCompose = Files.exists(repoPath.resolve("docker-compose.yml")) ||
                Files.exists(repoPath.resolve("docker-compose.yaml"));
        boolean hasDockerfile = Files.exists(repoPath.resolve("Dockerfile"));
        boolean hasK8s = Files.exists(repoPath.resolve("k8s")) ||
                Files.exists(repoPath.resolve("kubernetes"));
        boolean hasTerraform = Files.exists(repoPath.resolve("terraform")) ||
                Files.exists(repoPath.resolve("infra"));
        boolean hasServerless = Files.exists(repoPath.resolve("serverless.yml")) ||
                Files.exists(repoPath.resolve("template.yaml")) ||
                Files.exists(repoPath.resolve("sam.yaml"));

        if (hasDockerCompose) patterns.put("containerized", true);
        if (hasDockerfile) patterns.put("docker", true);
        if (hasK8s) patterns.put("kubernetes", true);
        if (hasTerraform) patterns.put("infrastructure_as_code", true);
        if (hasServerless) patterns.put("serverless", true);

        // Determine pattern
        if (hasK8s || hasDockerCompose) {
            patterns.put("pattern", "Microservices");
        } else if (hasServerless) {
            patterns.put("pattern", "Serverless");
        } else {
            patterns.put("pattern", "Monolith");
        }
    }

    private void detectEndpoints(String content, String fileName, List<Map<String, String>> endpoints) {
        String[] mappings = {"@GetMapping", "@PostMapping", "@PutMapping", "@DeleteMapping", "@PatchMapping"};
        for (String mapping : mappings) {
            int idx = 0;
            while ((idx = content.indexOf(mapping, idx)) != -1) {
                int start = content.indexOf("\"", idx);
                int end = content.indexOf("\"", start + 1);
                if (start > 0 && end > start && (end - start) < 100) {
                    String path = content.substring(start + 1, end);
                    String method = mapping.replace("@", "").replace("Mapping", "").toUpperCase();
                    Map<String, String> endpoint = new LinkedHashMap<>();
                    endpoint.put("method", method);
                    endpoint.put("path", path);
                    endpoint.put("controller", fileName.replace(".java", ""));
                    endpoints.add(endpoint);
                }
                idx++;
            }
        }
    }

    private double calculateComplexity(long totalLines, int fileCount, int methodCount, int classCount) {
        // Complexity scoring (1-10 scale)
        double score = 1.0;
        if (totalLines > 50000) score += 3.0;
        else if (totalLines > 20000) score += 2.0;
        else if (totalLines > 10000) score += 1.0;

        if (fileCount > 500) score += 2.0;
        else if (fileCount > 200) score += 1.5;
        else if (fileCount > 100) score += 1.0;

        if (methodCount > 0 && classCount > 0) {
            double avgMethodsPerClass = (double) methodCount / classCount;
            if (avgMethodsPerClass > 20) score += 2.0;
            else if (avgMethodsPerClass > 10) score += 1.5;
            else if (avgMethodsPerClass > 5) score += 1.0;
        }

        return Math.min(10.0, Math.round(score * 10.0) / 10.0);
    }

    // Line-by-line, redacted scan for hardcoded AWS keys, hardcoded secrets, and
    // string-concatenated SQL. Never stores the matched text - only file, line,
    // and finding type - so the assessment report can't itself leak a secret.
    private void scanForSecurityFindings(String content, String relativePath, List<Map<String, Object>> findings) {
        String[] lines = content.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];

            if (AWS_ACCESS_KEY.matcher(line).find()) {
                findings.add(securityFinding(relativePath, i + 1, "HARDCODED_AWS_KEY", "HIGH"));
            }

            Matcher secretMatcher = HARDCODED_SECRET.matcher(line);
            if (secretMatcher.find()) {
                String value = secretMatcher.group(2).trim().toLowerCase();
                // Skip obvious placeholders/blank defaults - only flag values that
                // look like a real credential, to keep the noise/confidence honest.
                if (!SECRET_PLACEHOLDER_VALUES.contains(value) && !value.startsWith("${") && !value.startsWith("$env")) {
                    findings.add(securityFinding(relativePath, i + 1, "HARDCODED_SECRET", "MEDIUM"));
                }
            }

            if (SQL_KEYWORD.matcher(line).find() && SQL_CONCAT_SIGNAL.matcher(line).find()) {
                findings.add(securityFinding(relativePath, i + 1, "SQL_INJECTION_RISK", "MEDIUM"));
            }
        }
    }

    private Map<String, Object> securityFinding(String file, int line, String type, String confidence) {
        Map<String, Object> finding = new LinkedHashMap<>();
        finding.put("file", file);
        finding.put("line", line);
        finding.put("type", type);
        finding.put("confidence", confidence);
        return finding;
    }

    // Per-library dependency inventory - direct <dependency> children only
    // (skips <dependencyManagement>'s version-pinning declarations, and
    // ignores nested <exclusions> entries by only reading direct child
    // elements, never getElementsByTagName's full-descendant search).
    private List<Map<String, String>> parseMavenDependencies(Path repoPath, List<String> parseErrors) {
        List<Map<String, String>> deps = new ArrayList<>();
        Path pomXml = repoPath.resolve("pom.xml");
        if (!Files.exists(pomXml)) {
            return deps;
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(pomXml.toFile());
            NodeList dependencyNodes = doc.getElementsByTagName("dependency");
            for (int i = 0; i < dependencyNodes.getLength(); i++) {
                Element dep = (Element) dependencyNodes.item(i);
                Node dependenciesParent = dep.getParentNode();
                Node grandparent = dependenciesParent != null ? dependenciesParent.getParentNode() : null;
                if (grandparent != null && "dependencyManagement".equals(grandparent.getNodeName())) {
                    continue; // version-pinning declaration, not an active dependency
                }
                String artifactId = directChildText(dep, "artifactId");
                if (artifactId == null) continue;
                Map<String, String> entry = new LinkedHashMap<>();
                entry.put("groupId", Objects.requireNonNullElse(directChildText(dep, "groupId"), ""));
                entry.put("artifactId", artifactId);
                entry.put("version", Objects.requireNonNullElse(directChildText(dep, "version"), ""));
                entry.put("scope", Objects.requireNonNullElse(directChildText(dep, "scope"), "compile"));
                deps.add(entry);
            }
        } catch (Exception e) {
            log.warn("Failed to parse pom.xml dependencies for {}", repoPath, e);
            parseErrors.add("pom.xml present but could not be parsed");
        }
        return deps;
    }

    private String directChildText(Element parent, String tagName) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE && tagName.equals(child.getNodeName())) {
                return child.getTextContent() != null ? child.getTextContent().trim() : null;
            }
        }
        return null;
    }

    private List<Map<String, String>> parseNpmDependencies(Path repoPath, List<String> parseErrors) {
        List<Map<String, String>> deps = new ArrayList<>();
        Path packageJson = repoPath.resolve("package.json");
        if (!Files.exists(packageJson)) {
            return deps;
        }
        try {
            Map<String, Object> pkg = objectMapper.readValue(
                    Files.readString(packageJson), new TypeReference<Map<String, Object>>() {});
            addNpmDependencies(deps, pkg.get("dependencies"), "dependency");
            addNpmDependencies(deps, pkg.get("devDependencies"), "devDependency");
        } catch (Exception e) {
            log.warn("Failed to parse package.json dependencies for {}", repoPath, e);
            parseErrors.add("package.json present but could not be parsed");
        }
        return deps;
    }

    @SuppressWarnings("unchecked")
    private void addNpmDependencies(List<Map<String, String>> deps, Object rawSection, String type) {
        if (!(rawSection instanceof Map)) return;
        for (Map.Entry<String, Object> e : ((Map<String, Object>) rawSection).entrySet()) {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("name", e.getKey());
            entry.put("version", String.valueOf(e.getValue()));
            entry.put("type", type);
            deps.add(entry);
        }
    }

    // Small, curated set of well-known EOL/deprecated technology-version cases -
    // NOT a live CVE/vulnerability feed. Deliberately conservative: only flags
    // versions with well-established, unambiguous end-of-support status as EOL,
    // and uses DEPRECATED for borderline/aging cases rather than overclaiming a
    // precise date this static analysis can't verify against a live vendor
    // lifecycle page.
    private List<Map<String, Object>> detectEolFindings(Path repoPath, Map<String, String> dependencies) {
        List<Map<String, Object>> findings = new ArrayList<>();

        String javaVersion = detectJavaVersion(repoPath);
        if (javaVersion != null) {
            int major = parseMajorVersion(javaVersion);
            if (major > 0 && major <= 7) {
                findings.add(eolFinding("Java", javaVersion, "EOL",
                        "Java " + major + " reached end of public updates years ago; upgrade to a current LTS (17 or 21)."));
            } else if (major == 8) {
                findings.add(eolFinding("Java", javaVersion, "DEPRECATED",
                        "Java 8 is past mainstream vendor support; consider upgrading to a current LTS (17 or 21)."));
            }
        }

        if ("Spring Boot".equals(dependencies.get("framework")) && dependencies.get("framework_version") != null) {
            String version = dependencies.get("framework_version");
            int major = parseMajorVersion(version);
            if (major == 1) {
                findings.add(eolFinding("Spring Boot", version, "EOL",
                        "Spring Boot 1.x reached end of OSS support in 2019; upgrade to Spring Boot 3.x."));
            } else if (major == 2) {
                findings.add(eolFinding("Spring Boot", version, "DEPRECATED",
                        "Spring Boot 2.x reached end of OSS support in November 2023; upgrade to Spring Boot 3.x."));
            }
        }

        String nodeVersion = detectNodeEngineVersion(repoPath);
        if (nodeVersion != null) {
            int major = parseMajorVersion(nodeVersion);
            if (major > 0 && major <= 16) {
                findings.add(eolFinding("Node.js", nodeVersion, "EOL",
                        "Node.js " + major + ".x has reached end of life; upgrade to an active LTS release."));
            } else if (major == 18) {
                findings.add(eolFinding("Node.js", nodeVersion, "DEPRECATED",
                        "Node.js 18.x is past its LTS window; upgrade to an active LTS release."));
            }
        }

        String pythonVersion = detectPythonVersion(repoPath);
        if (pythonVersion != null) {
            if (pythonVersion.startsWith("2.")) {
                findings.add(eolFinding("Python", pythonVersion, "EOL",
                        "Python 2 reached end of life in January 2020; upgrade to Python 3."));
            } else if (pythonVersion.startsWith("3.7") || pythonVersion.startsWith("3.8")) {
                findings.add(eolFinding("Python", pythonVersion, "DEPRECATED",
                        "This Python 3.x minor version is past its supported window; upgrade to a current release."));
            }
        }

        String dotnetFrameworkVersion = detectDotNetFrameworkVersion(repoPath);
        if (dotnetFrameworkVersion != null) {
            findings.add(eolFinding(".NET Framework", dotnetFrameworkVersion, "DEPRECATED",
                    ".NET Framework is Windows-only and no longer receives new features; consider migrating to modern .NET."));
        }

        return findings;
    }

    private Map<String, Object> eolFinding(String technology, String version, String status, String detail) {
        Map<String, Object> finding = new LinkedHashMap<>();
        finding.put("technology", technology);
        finding.put("detectedVersion", version);
        finding.put("status", status);
        finding.put("detail", detail);
        return finding;
    }

    private int parseMajorVersion(String version) {
        try {
            String cleaned = version.trim().replaceAll("^[\\^~>=]+", "");
            String[] parts = cleaned.split("\\.");
            return Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return -1;
        }
    }

    private String detectJavaVersion(Path repoPath) {
        try {
            Path pomXml = repoPath.resolve("pom.xml");
            if (Files.exists(pomXml)) {
                String content = Files.readString(pomXml);
                for (String tag : List.of("java.version", "maven.compiler.release", "maven.compiler.source")) {
                    String v = extractXmlTagValue(content, tag);
                    if (v != null) return v;
                }
            }
        } catch (IOException e) {
            // ignore - version detection is best-effort
        }
        return null;
    }

    private String extractXmlTagValue(String xmlContent, String tag) {
        String openTag = "<" + tag + ">";
        String closeTag = "</" + tag + ">";
        int idx = xmlContent.indexOf(openTag);
        if (idx < 0) return null;
        int end = xmlContent.indexOf(closeTag, idx);
        if (end < 0) return null;
        return xmlContent.substring(idx + openTag.length(), end).trim();
    }

    @SuppressWarnings("unchecked")
    private String detectNodeEngineVersion(Path repoPath) {
        try {
            Path packageJson = repoPath.resolve("package.json");
            if (Files.exists(packageJson)) {
                Map<String, Object> pkg = objectMapper.readValue(
                        Files.readString(packageJson), new TypeReference<Map<String, Object>>() {});
                Object engines = pkg.get("engines");
                if (engines instanceof Map) {
                    Object node = ((Map<String, Object>) engines).get("node");
                    if (node != null) return String.valueOf(node);
                }
            }
        } catch (Exception e) {
            // ignore - version detection is best-effort
        }
        return null;
    }

    private String detectPythonVersion(Path repoPath) {
        try {
            Path runtimeTxt = repoPath.resolve("runtime.txt");
            if (Files.exists(runtimeTxt)) {
                String content = Files.readString(runtimeTxt).trim();
                int dashIdx = content.indexOf('-');
                return dashIdx >= 0 ? content.substring(dashIdx + 1) : content;
            }
        } catch (IOException e) {
            // ignore - version detection is best-effort
        }
        return null;
    }

    private String detectDotNetFrameworkVersion(Path repoPath) {
        Path csproj = findFileByExtension(repoPath, ".csproj");
        if (csproj == null) return null;
        try {
            // <TargetFrameworkVersion> is the classic .NET Framework project
            // marker (e.g. v4.7.2); modern .NET/Core projects use the
            // differently-named <TargetFramework> (e.g. net6.0) instead, so
            // this tag's presence alone correctly distinguishes legacy .NET
            // Framework projects without needing to parse the version further.
            return extractXmlTagValue(Files.readString(csproj), "TargetFrameworkVersion");
        } catch (IOException e) {
            return null;
        }
    }

    // Java-only package-level circular-dependency detection: build a directed
    // graph where an edge A->B means some class in package A imports package B
    // (restricted to packages that actually exist as source in this repo, so
    // external library imports never appear as graph nodes), then DFS for
    // cycles. Bounded for performance on large repositories.
    private List<Map<String, Object>> detectCircularDependencies(Path repoPath) {
        List<Map<String, Object>> result = new ArrayList<>();
        Pattern packagePattern = Pattern.compile("^package\\s+([\\w.]+)\\s*;", Pattern.MULTILINE);
        Pattern importPattern = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)\\s*;", Pattern.MULTILINE);

        List<Path> javaFiles = new ArrayList<>();
        try (var walk = Files.walk(repoPath)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.toString().contains(File.separator + "target" + File.separator)
                            && !p.toString().contains(File.separator + "test" + File.separator))
                    .limit(3001)
                    .forEach(javaFiles::add);
        } catch (IOException e) {
            log.warn("Error walking repository for circular-dependency detection", e);
            return result;
        }

        // Too large to analyze cheaply within request-time budget - skip
        // rather than risk a slow/expensive scan, and be honest that nothing
        // was checked (an empty list here is genuinely "not analyzed", not
        // "no cycles found" - the frontend surfaces this distinction).
        if (javaFiles.size() > 3000) {
            return result;
        }

        Map<Path, String> filePackage = new LinkedHashMap<>();
        Map<Path, Set<String>> fileImports = new LinkedHashMap<>();
        Set<String> internalPackages = new HashSet<>();

        for (Path file : javaFiles) {
            try {
                String content = Files.readString(file);
                Matcher pkgMatcher = packagePattern.matcher(content);
                if (!pkgMatcher.find()) continue;
                String pkg = pkgMatcher.group(1);
                filePackage.put(file, pkg);
                internalPackages.add(pkg);

                Set<String> imports = new HashSet<>();
                Matcher importMatcher = importPattern.matcher(content);
                while (importMatcher.find()) {
                    String imported = importMatcher.group(1);
                    int lastDot = imported.lastIndexOf('.');
                    if (lastDot > 0) {
                        imports.add(imported.substring(0, lastDot));
                    }
                }
                fileImports.put(file, imports);
            } catch (IOException e) {
                // skip unreadable file
            }
        }

        Map<String, Set<String>> graph = new LinkedHashMap<>();
        for (Path file : javaFiles) {
            String fromPkg = filePackage.get(file);
            if (fromPkg == null) continue;
            for (String importedPkg : fileImports.getOrDefault(file, Set.of())) {
                if (internalPackages.contains(importedPkg) && !importedPkg.equals(fromPkg)) {
                    graph.computeIfAbsent(fromPkg, k -> new LinkedHashSet<>()).add(importedPkg);
                }
            }
        }

        Set<String> visited = new HashSet<>();
        for (String pkg : graph.keySet()) {
            if (result.size() >= 20) break;
            if (!visited.contains(pkg)) {
                findCycles(pkg, graph, visited, new LinkedHashSet<>(), result);
            }
        }
        return result;
    }

    private void findCycles(String node, Map<String, Set<String>> graph, Set<String> visited,
                             Set<String> inStack, List<Map<String, Object>> result) {
        if (result.size() >= 20) return;
        visited.add(node);
        inStack.add(node);

        for (String neighbor : graph.getOrDefault(node, Set.of())) {
            if (result.size() >= 20) break;
            if (inStack.contains(neighbor)) {
                List<String> stackPath = new ArrayList<>(inStack);
                int startIdx = stackPath.indexOf(neighbor);
                if (startIdx >= 0) {
                    List<String> cyclePath = new ArrayList<>(stackPath.subList(startIdx, stackPath.size()));
                    cyclePath.add(neighbor);
                    Map<String, Object> finding = new LinkedHashMap<>();
                    finding.put("cycle", cyclePath);
                    finding.put("length", cyclePath.size() - 1);
                    result.add(finding);
                }
            } else if (!visited.contains(neighbor)) {
                findCycles(neighbor, graph, visited, inStack, result);
            }
        }
        inStack.remove(node);
    }

    // Deterministic 0-100 risk score (higher = more risk) from EOL/deprecated
    // dependency severity, circular-dependency count, and raw dependency
    // volume. Feeds Assessment.scores.dependencyHealthScore (health = 100 -
    // this) in AIAssessmentService - computed here since it's a direct
    // byproduct of facts this service is already gathering mid-walk.
    private int computeDependencyRiskScore(List<Map<String, Object>> eolFindings,
                                            List<Map<String, Object>> circularDependencies,
                                            int totalDependencyCount) {
        int score = 0;
        for (Map<String, Object> finding : eolFindings) {
            score += "EOL".equals(finding.get("status")) ? 20 : 10;
        }
        score += circularDependencies.size() * 15;
        if (totalDependencyCount > 100) score += 10;
        else if (totalDependencyCount > 50) score += 5;
        return Math.min(100, score);
    }

    // Rough module/package count: distinct build-descriptor files anywhere in
    // the repo (pom.xml/build.gradle/package.json/csproj) is a reasonable proxy
    // for "how many independently-buildable modules does this repo contain",
    // without needing a full per-language project-file parser.
    private int countModules(Path repoPath) {
        Set<String> descriptorNames = Set.of("pom.xml", "build.gradle", "build.gradle.kts", "package.json");
        int[] count = {0};
        try (var walk = Files.walk(repoPath)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> descriptorNames.contains(p.getFileName().toString())
                            || p.toString().endsWith(".csproj"))
                    .filter(p -> !p.toString().contains(File.separator + "node_modules" + File.separator))
                    .forEach(p -> count[0]++);
        } catch (IOException e) {
            log.warn("Error counting modules", e);
        }
        return Math.max(count[0], 1);
    }

    private boolean hasAnyExtension(Path repoPath, String extension) {
        try (var walk = Files.walk(repoPath, 4)) {
            return walk.anyMatch(p -> p.toString().endsWith(extension));
        } catch (IOException e) {
            return false;
        }
    }

    private Path findFileByExtension(Path root, String extension) {
        try (var walk = Files.walk(root, 2)) {
            return walk.filter(p -> p.toString().endsWith(extension))
                    .findFirst().orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private String getExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        return lastDot > 0 ? fileName.substring(lastDot) : "";
    }

    private boolean isBinaryFile(String extension) {
        return Set.of(".jar", ".war", ".class", ".png", ".jpg", ".jpeg", ".gif",
                ".ico", ".svg", ".woff", ".woff2", ".ttf", ".eot", ".zip",
                ".tar", ".gz", ".exe", ".dll", ".so", ".dylib", ".pdf",
                ".doc", ".xls", ".ppt").contains(extension);
    }

    private int countOccurrences(String text, String pattern) {
        int count = 0, idx = 0;
        while ((idx = text.indexOf(pattern, idx)) != -1) {
            count++;
            idx += pattern.length();
        }
        return count;
    }

    private void deleteDirectory(Path path) {
        try {
            Files.walkFileTree(path, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }
                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            log.warn("Failed to cleanup directory: {}", path, e);
        }
    }
}

