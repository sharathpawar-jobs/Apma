package com.apma.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

@Service
public class BedrockService {

    private static final Logger log = LoggerFactory.getLogger(BedrockService.class);
    private final BedrockRuntimeClient bedrockClient;
    private final ObjectMapper objectMapper;

    @Value("")
    private String modelId;

    public BedrockService(BedrockRuntimeClient bedrockClient, ObjectMapper objectMapper) {
        this.bedrockClient = bedrockClient;
        this.objectMapper = objectMapper;
    }

    public BedrockResponse invokeModel(String systemPrompt, String userPrompt) {
        try {
            log.info("Invoking Bedrock model: {} (prompt length: {} chars)", modelId, userPrompt.length());

            ObjectNode requestBody = objectMapper.createObjectNode();
            requestBody.put("anthropic_version", "bedrock-2023-05-31");
            requestBody.put("max_tokens", 4096);
            requestBody.put("temperature", 0.3);
            requestBody.put("system", systemPrompt);

            ArrayNode messages = requestBody.putArray("messages");
            ObjectNode userMessage = messages.addObject();
            userMessage.put("role", "user");
            ArrayNode content = userMessage.putArray("content");
            ObjectNode textContent = content.addObject();
            textContent.put("type", "text");
            textContent.put("text", userPrompt);

            String requestJson = objectMapper.writeValueAsString(requestBody);

            InvokeModelRequest request = InvokeModelRequest.builder()
                    .modelId(modelId)
                    .contentType("application/json")
                    .accept("application/json")
                    .body(SdkBytes.fromUtf8String(requestJson))
                    .build();

            InvokeModelResponse response = bedrockClient.invokeModel(request);
            String responseJson = response.body().asUtf8String();
            JsonNode responseNode = objectMapper.readTree(responseJson);

            String outputText = responseNode.path("content").get(0).path("text").asText();
            int inputTokens = responseNode.path("usage").path("input_tokens").asInt(0);
            int outputTokens = responseNode.path("usage").path("output_tokens").asInt(0);

            log.info("Bedrock response received. Tokens: input={}, output={}", inputTokens, outputTokens);

            return new BedrockResponse(outputText, inputTokens, outputTokens);

        } catch (Exception e) {
            log.error("Bedrock invocation failed: {}", e.getMessage(), e);
            throw new RuntimeException("AI model invocation failed: " + e.getMessage(), e);
        }
    }

    public static class BedrockResponse {
        private final String content;
        private final int inputTokens;
        private final int outputTokens;

        public BedrockResponse(String content, int inputTokens, int outputTokens) {
            this.content = content;
            this.inputTokens = inputTokens;
            this.outputTokens = outputTokens;
        }

        public String getContent() { return content; }
        public int getInputTokens() { return inputTokens; }
        public int getOutputTokens() { return outputTokens; }
    }
}