package com.modernize.platform.service;

/**
 * The detected runtime stack of an analyzed project, plus the conventions that
 * follow from it (health check path, container port). Computed once by
 * {@link AppStackDetector} and shared by everything that needs to agree on
 * these values - Terraform generation, Dockerfile generation, and the
 * migration guide - so they can't drift out of sync with each other the way
 * the hardcoded "/actuator/health" assumption previously did.
 */
public record AppStack(Kind kind, String healthCheckPath, int containerPort) {

    public enum Kind {
        JAVA_MAVEN, JAVA_GRADLE,
        NODE,
        PYTHON_DJANGO, PYTHON_FLASK, PYTHON_FASTAPI, PYTHON_GENERIC,
        DOTNET_CORE, DOTNET_FRAMEWORK,
        PHP,
        COBOL,
        UNKNOWN
    }

    public boolean isJava() {
        return kind == Kind.JAVA_MAVEN || kind == Kind.JAVA_GRADLE;
    }

    public boolean isPython() {
        return kind == Kind.PYTHON_DJANGO || kind == Kind.PYTHON_FLASK
                || kind == Kind.PYTHON_FASTAPI || kind == Kind.PYTHON_GENERIC;
    }
}
