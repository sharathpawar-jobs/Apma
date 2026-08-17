package com.modernize.platform.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

import java.time.Duration;

@Configuration
public class BedrockConfig {

    @Value("${aws.region:us-east-1}")
    private String region;

    @Value("${aws.bedrock.model-id:anthropic.claude-3-sonnet-20240229-v1:0}")
    private String modelId;

    @Value("${aws.bedrock.max-tokens:4096}")
    private int maxTokens;

    // Token budget for the second, isolated "deep findings" call (per-candidate
    // microservices detail, code-quality findings, richer roadmap) - kept well
    // under the model's 8192 cap since its ask is narrower than the base
    // assessment's already-tight 8000-token call.
    @Value("${aws.bedrock.deep-max-tokens:6000}")
    private int deepMaxTokens;

    @Value("${aws.bedrock.temperature:0.3}")
    private double temperature;

    @Value("${aws.bedrock.mock-enabled:false}")
    private boolean mockEnabled;

    // Prompt-injection/jailbreak protection (P1 fix) - blank means disabled,
    // so the app never hard-fails if a guardrail isn't configured for a given
    // environment. See AIAssessmentService's InvokeModelRequest calls.
    @Value("${aws.bedrock.guardrail-id:}")
    private String guardrailId;

    @Value("${aws.bedrock.guardrail-version:}")
    private String guardrailVersion;

    @Bean
    public BedrockRuntimeClient bedrockRuntimeClient() {
        if (mockEnabled) {
            return null; // Service layer handles null client with mock responses
        }

        // The default socket read timeout (Apache HTTP client, ~50s) is too
        // short for an 8000-max-token generation on Claude 3.5 Sonnet, which
        // can legitimately take well over a minute for a detailed 19-category
        // assessment - discovered via a real timed-out invocation while
        // raising max-tokens for this feature. Note apiCallTimeout/
        // apiCallAttemptTimeout on ClientOverrideConfiguration do NOT control
        // this - they cap the overall SDK operation, not the underlying
        // socket's read timeout, so the fix has to go through the HTTP client
        // builder itself. Assessment generation already runs @Async, so a
        // longer timeout costs nothing in UX; it just needs to not fail
        // prematurely mid-generation.
        return BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .httpClientBuilder(ApacheHttpClient.builder()
                        .socketTimeout(Duration.ofMinutes(4))
                        .connectionTimeout(Duration.ofSeconds(30)))
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallTimeout(Duration.ofMinutes(4))
                        .apiCallAttemptTimeout(Duration.ofMinutes(4))
                        .build())
                .build();
    }

    public String getModelId() {
        return modelId;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public int getDeepMaxTokens() {
        return deepMaxTokens;
    }

    public double getTemperature() {
        return temperature;
    }

    public boolean isMockEnabled() {
        return mockEnabled;
    }

    public String getGuardrailId() {
        return guardrailId;
    }

    public String getGuardrailVersion() {
        return guardrailVersion;
    }

    public boolean isGuardrailConfigured() {
        return guardrailId != null && !guardrailId.isBlank()
                && guardrailVersion != null && !guardrailVersion.isBlank();
    }
}
