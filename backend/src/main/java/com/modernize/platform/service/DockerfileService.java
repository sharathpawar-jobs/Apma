package com.modernize.platform.service;

import org.springframework.stereotype.Service;

/**
 * Generates a starter Dockerfile matched to the detected app stack. Legacy
 * repos this platform targets frequently have no Dockerfile at all - the
 * migration guide's "docker build ." step silently assumed one already
 * existed, which was never true for most of the technologies this platform
 * claims to support (COBOL, old .NET Framework, etc).
 * <p>
 * These are starting points, not guaranteed-correct builds: entry points
 * (Flask's app module, .NET's output assembly name, etc.) can't be known
 * without actually reading the app's code, so those spots are called out
 * with comments rather than silently guessed at.
 */
@Service
public class DockerfileService {

    public String generate(AppStack stack) {
        int port = stack.containerPort();
        String health = stack.healthCheckPath();

        return switch (stack.kind()) {
            case JAVA_MAVEN -> javaMaven(port, health);
            case JAVA_GRADLE -> javaGradle(port, health);
            case NODE -> node(port, health);
            case PYTHON_DJANGO -> pythonDjango(port, health);
            case PYTHON_FLASK -> pythonFlask(port, health);
            case PYTHON_FASTAPI -> pythonFastapi(port, health);
            case PYTHON_GENERIC -> pythonGeneric(port, health);
            case DOTNET_CORE -> dotnetCore(port, health);
            case DOTNET_FRAMEWORK -> dotnetFramework(port, health);
            case PHP -> php(port, health);
            case COBOL -> cobol(port, health);
            case UNKNOWN -> unknown(port, health);
        };
    }

    private String healthcheck(int port, String path, String probeCmd) {
        return """
                HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \\
                    CMD %s
                """.formatted(probeCmd.formatted(port, path));
    }

    private String javaMaven(int port, String health) {
        return """
                # Generated for: Java (Maven). Verify the build actually produces a
                # single runnable jar under target/ - adjust the COPY line if your
                # packaging differs (e.g. a WAR, or a multi-module build).
                FROM maven:3.9-eclipse-temurin-21 AS builder
                WORKDIR /app
                COPY . .
                RUN mvn package -DskipTests -B

                FROM eclipse-temurin:21-jre-alpine
                WORKDIR /app
                RUN addgroup -S appgroup && adduser -S appuser -G appgroup
                COPY --from=builder /app/target/*.jar app.jar
                USER appuser
                EXPOSE %d
                %s
                ENTRYPOINT ["java", "-jar", "app.jar"]
                """.formatted(port, healthcheck(port, health, "wget -qO- http://localhost:%d%s || exit 1"));
    }

    private String javaGradle(int port, String health) {
        return """
                # Generated for: Java (Gradle). Verify the build actually produces a
                # single runnable jar under build/libs/ - adjust if your packaging differs.
                FROM gradle:8-jdk21 AS builder
                WORKDIR /app
                COPY . .
                RUN gradle build -x test --no-daemon

                FROM eclipse-temurin:21-jre-alpine
                WORKDIR /app
                RUN addgroup -S appgroup && adduser -S appuser -G appgroup
                COPY --from=builder /app/build/libs/*.jar app.jar
                USER appuser
                EXPOSE %d
                %s
                ENTRYPOINT ["java", "-jar", "app.jar"]
                """.formatted(port, healthcheck(port, health, "wget -qO- http://localhost:%d%s || exit 1"));
    }

    private String node(int port, String health) {
        return """
                # Generated for: Node.js. Assumes `npm start` runs the app (i.e. a
                # "start" script in package.json) - adjust the final CMD if your app
                # is launched differently.
                FROM node:20-alpine AS builder
                WORKDIR /app
                COPY package*.json ./
                RUN npm ci
                COPY . .
                RUN npm run build --if-present

                FROM node:20-alpine
                WORKDIR /app
                ENV NODE_ENV=production
                RUN addgroup -S appgroup && adduser -S appuser -G appgroup
                COPY --from=builder /app .
                RUN npm ci --omit=dev
                USER appuser
                EXPOSE %d
                %s
                CMD ["npm", "start"]
                """.formatted(port, healthcheck(port, health, "wget -qO- http://localhost:%d%s || exit 1"));
    }

    private String pythonDjango(int port, String health) {
        return """
                # Generated for: Python (Django). Uses the dev server as a
                # placeholder - for production, replace the CMD with gunicorn
                # pointed at your actual WSGI module, e.g.:
                #   gunicorn --bind 0.0.0.0:%d yourproject.wsgi:application
                FROM python:3.12-slim
                WORKDIR /app
                COPY requirements.txt .
                RUN pip install --no-cache-dir -r requirements.txt
                COPY . .
                RUN useradd -m appuser
                USER appuser
                EXPOSE %d
                %s
                CMD ["python", "manage.py", "runserver", "0.0.0.0:%d"]
                """.formatted(port, port, healthcheck(port, health, "python -c \"import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://localhost:%d%s').status==200 else 1)\""), port);
    }

    private String pythonFlask(int port, String health) {
        return """
                # Generated for: Python (Flask). Assumes app.py defines a Flask
                # instance named `app` and runs it directly - adjust the CMD if
                # your entry point/module name differs, or switch to gunicorn for
                # production: gunicorn --bind 0.0.0.0:%d app:app
                FROM python:3.12-slim
                WORKDIR /app
                COPY requirements.txt .
                RUN pip install --no-cache-dir -r requirements.txt
                COPY . .
                RUN useradd -m appuser
                USER appuser
                ENV FLASK_RUN_HOST=0.0.0.0
                ENV FLASK_RUN_PORT=%d
                EXPOSE %d
                %s
                CMD ["python", "app.py"]
                """.formatted(port, port, port, healthcheck(port, health, "python -c \"import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://localhost:%d%s').status==200 else 1)\""));
    }

    private String pythonFastapi(int port, String health) {
        return """
                # Generated for: Python (FastAPI). Assumes main.py defines a
                # FastAPI instance named `app` - adjust "main:app" below if your
                # module/variable name differs.
                FROM python:3.12-slim
                WORKDIR /app
                COPY requirements.txt .
                RUN pip install --no-cache-dir -r requirements.txt uvicorn
                COPY . .
                RUN useradd -m appuser
                USER appuser
                EXPOSE %d
                %s
                CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "%d"]
                """.formatted(port, healthcheck(port, health, "python -c \"import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://localhost:%d%s').status==200 else 1)\""), port);
    }

    private String pythonGeneric(int port, String health) {
        return """
                # Generated for: Python (framework not detected). Replace the CMD
                # below with however this application is actually started.
                FROM python:3.12-slim
                WORKDIR /app
                COPY requirements.txt .
                RUN pip install --no-cache-dir -r requirements.txt
                COPY . .
                RUN useradd -m appuser
                USER appuser
                EXPOSE %d
                %s
                CMD ["python", "app.py"]
                """.formatted(port, healthcheck(port, health, "python -c \"import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://localhost:%d%s').status==200 else 1)\""));
    }

    private String dotnetCore(int port, String health) {
        return """
                # Generated for: .NET (Core/5+). Replace YourApp.dll below with the
                # actual output assembly name (matches your .csproj's <AssemblyName>,
                # or the .csproj file name if unset).
                FROM mcr.microsoft.com/dotnet/sdk:8.0 AS builder
                WORKDIR /app
                COPY . .
                RUN dotnet publish -c Release -o /app/publish

                FROM mcr.microsoft.com/dotnet/aspnet:8.0
                WORKDIR /app
                COPY --from=builder /app/publish .
                ENV ASPNETCORE_URLS=http://+:%d
                EXPOSE %d
                %s
                ENTRYPOINT ["dotnet", "YourApp.dll"]
                """.formatted(port, port, healthcheck(port, health, "wget -qO- http://localhost:%d%s || exit 1"));
    }

    private String dotnetFramework(int port, String health) {
        return """
                # Generated for: .NET Framework (legacy, pre-.NET-Core).
                #
                # IMPORTANT: .NET Framework requires WINDOWS containers, not Linux.
                # The Terraform this platform generates provisions Linux-based ECS
                # Fargate, which CANNOT run this image. Before using this Dockerfile
                # you need to either:
                #   1) Set up Windows-based ECS/Fargate infrastructure separately
                #      (not covered by the generated Terraform), or
                #   2) Port the application to modern .NET (8+), which can then use
                #      the standard Linux-based infrastructure this platform generates.
                #      Option 2 is usually the better long-term move for a
                #      modernization project.
                #
                # This template is a starting point for option 1 only.
                FROM mcr.microsoft.com/dotnet/framework/sdk:4.8-windowsservercore-ltsc2022 AS builder
                WORKDIR C:\\app
                COPY . .
                RUN msbuild /p:Configuration=Release /p:OutputPath=C:\\app\\publish

                FROM mcr.microsoft.com/dotnet/framework/aspnet:4.8-windowsservercore-ltsc2022
                WORKDIR C:\\inetpub\\wwwroot
                COPY --from=builder C:\\app\\publish .
                EXPOSE %d
                %s
                """.formatted(port, healthcheck(port, health, "powershell -Command \"try { (Invoke-WebRequest -Uri http://localhost:%d%s -UseBasicParsing).StatusCode -eq 200 } catch { exit 1 }\""));
    }

    private String php(int port, String health) {
        return """
                # Generated for: PHP. Uses Apache with mod_php, reconfigured to
                # listen on %d to match this project's container_port convention.
                FROM php:8.2-apache
                WORKDIR /var/www/html
                RUN sed -i 's/80/%d/g' /etc/apache2/ports.conf /etc/apache2/sites-available/000-default.conf
                COPY . .
                RUN a2enmod rewrite
                EXPOSE %d
                %s
                """.formatted(port, port, port, healthcheck(port, health, "curl -f http://localhost:%d%s || exit 1"));
    }

    private String cobol(int port, String health) {
        return """
                # Generated for: COBOL.
                #
                # TEMPLATE ONLY - requires customization for your specific runtime.
                # There is no single standard way to containerize COBOL: it depends
                # heavily on your compiler/runtime (GnuCOBOL, Micro Focus, IBM
                # Enterprise COBOL, mainframe emulation, etc.) and whether the
                # program is a batch job, a CICS transaction, or something else
                # entirely. This uses GnuCOBOL (open source) as a illustrative
                # starting point only - replace the build/run steps with whatever
                # matches your actual COBOL toolchain.
                FROM ubuntu:22.04 AS builder
                RUN apt-get update && apt-get install -y gnucobol4 && rm -rf /var/lib/apt/lists/*
                WORKDIR /app
                COPY . .
                # RUN cobc -x -o app your-main-program.cbl   # <- adjust source file name

                FROM ubuntu:22.04
                RUN apt-get update && apt-get install -y gnucobol4 && rm -rf /var/lib/apt/lists/*
                WORKDIR /app
                COPY --from=builder /app .
                EXPOSE %d
                # No HEALTHCHECK included - COBOL batch/CICS programs don't
                # typically expose an HTTP endpoint. If this is wrapped in a web
                # front-end, add one pointed at that front-end's %s path instead.
                CMD ["./app"]
                """.formatted(port, health);
    }

    private String unknown(int port, String health) {
        return """
                # Generated for: an undetected technology.
                #
                # This platform couldn't determine the language/framework well
                # enough to pick a real template. Replace this entirely with a
                # Dockerfile appropriate for your application - this is only a
                # placeholder so the file exists.
                FROM alpine:3.19
                WORKDIR /app
                COPY . .
                EXPOSE %d
                # CMD ["your-start-command-here"]
                """.formatted(port);
    }
}
