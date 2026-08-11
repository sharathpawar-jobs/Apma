package com.modernize.platform.service;

import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.model.Project;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Figures out what kind of application was analyzed, so downstream generators
 * (Terraform, Dockerfile, migration guide) all agree on the same health check
 * path and container conventions instead of each guessing independently.
 */
@Service
public class AppStackDetector {

    private static final int DEFAULT_PORT = 8080;
    private static final String GENERIC_HEALTH_PATH = "/health";
    private static final String SPRING_ACTUATOR_HEALTH_PATH = "/actuator/health";

    public AppStack detect(Project project, AnalysisResult analysis) {
        // Explicit user-selected source technology takes priority - it's the
        // only signal we have at all for COBOL (the analyzer can't detect
        // COBOL files) and for legacy .NET Framework vs modern .NET Core,
        // which look identical from file-extension detection alone.
        if (project.getSourceTechnology() == Project.SourceTechnology.COBOL) {
            return new AppStack(AppStack.Kind.COBOL, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if (project.getSourceTechnology() == Project.SourceTechnology.DOTNET_FRAMEWORK) {
            return new AppStack(AppStack.Kind.DOTNET_FRAMEWORK, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }

        Map<String, Object> frameworks = analysis != null && analysis.getFrameworksDetected() != null
                ? analysis.getFrameworksDetected() : Map.of();
        Map<String, String> dependencies = analysis != null && analysis.getDependencies() != null
                ? analysis.getDependencies() : Map.of();
        String primaryLanguage = analysis != null && analysis.getPrimaryLanguage() != null
                ? analysis.getPrimaryLanguage() : "";

        if (hasFramework(frameworks, dependencies, "spring_boot", "spring boot")) {
            return new AppStack(mavenOrGradle(dependencies), SPRING_ACTUATOR_HEALTH_PATH, DEFAULT_PORT);
        }
        if (hasFramework(frameworks, dependencies, "django", "django")) {
            return new AppStack(AppStack.Kind.PYTHON_DJANGO, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if (hasFramework(frameworks, dependencies, "flask", "flask")) {
            return new AppStack(AppStack.Kind.PYTHON_FLASK, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if (hasFramework(frameworks, dependencies, "fastapi", "fastapi")) {
            return new AppStack(AppStack.Kind.PYTHON_FASTAPI, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if (hasFramework(frameworks, dependencies, "aspnet_core", "asp.net core", "aspnet core")) {
            return new AppStack(AppStack.Kind.DOTNET_CORE, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if (hasFramework(frameworks, dependencies, "express", "express")
                || hasFramework(frameworks, dependencies, "nextjs", "next.js")
                || "JavaScript".equalsIgnoreCase(primaryLanguage) || "TypeScript".equalsIgnoreCase(primaryLanguage)) {
            return new AppStack(AppStack.Kind.NODE, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if ("Java".equalsIgnoreCase(primaryLanguage) || "Kotlin".equalsIgnoreCase(primaryLanguage)) {
            // Java without Spring Boot detected - still Java, just not Spring's
            // health path convention.
            return new AppStack(mavenOrGradle(dependencies), GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if ("Python".equalsIgnoreCase(primaryLanguage)) {
            return new AppStack(AppStack.Kind.PYTHON_GENERIC, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if ("C#".equalsIgnoreCase(primaryLanguage) || ".NET CLI".equals(dependencies.get("build_tool"))) {
            return new AppStack(AppStack.Kind.DOTNET_CORE, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }
        if ("PHP".equalsIgnoreCase(primaryLanguage)) {
            return new AppStack(AppStack.Kind.PHP, GENERIC_HEALTH_PATH, DEFAULT_PORT);
        }

        return new AppStack(AppStack.Kind.UNKNOWN, GENERIC_HEALTH_PATH, DEFAULT_PORT);
    }

    private AppStack.Kind mavenOrGradle(Map<String, String> dependencies) {
        return "Gradle".equals(dependencies.get("build_tool")) ? AppStack.Kind.JAVA_GRADLE : AppStack.Kind.JAVA_MAVEN;
    }

    private boolean isTrue(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v instanceof Boolean && (Boolean) v;
    }

    /**
     * GitAnalyzerService is supposed to set both frameworksDetected[flagKey]=true
     * and dependencies["framework"]="Human Readable Name" together, but real
     * stored data has been observed with frameworksDetected null/empty while the
     * dependencies string is still present - so check both rather than trusting
     * only the boolean map.
     */
    private boolean hasFramework(Map<String, Object> frameworksDetected, Map<String, String> dependencies,
                                  String flagKey, String... nameHints) {
        if (isTrue(frameworksDetected, flagKey)) {
            return true;
        }
        String dep = dependencies.getOrDefault("framework", "").toLowerCase(java.util.Locale.ROOT);
        for (String hint : nameHints) {
            if (dep.contains(hint.toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
