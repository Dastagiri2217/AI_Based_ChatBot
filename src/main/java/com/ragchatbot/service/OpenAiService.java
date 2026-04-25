// package com.ragchatbot.service;

// import com.fasterxml.jackson.databind.JsonNode;
// import com.fasterxml.jackson.databind.ObjectMapper;
// import lombok.extern.slf4j.Slf4j;
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.http.*;
// import org.springframework.stereotype.Service;
// import org.springframework.web.client.RestTemplate;

// import java.util.*;

// /**
//  * Handles all OpenAI API calls:
//  * - text-embedding-ada-002 for generating vector embeddings
//  * - gpt-3.5-turbo for chat completions
//  */
// @Slf4j
// @Service
// public class OpenAiService {

//     @Value("${openai.api-key}")
//     private String apiKey;

//     @Value("${openai.model:gpt-3.5-turbo}")
//     private String chatModel;

//     @Value("${openai.embedding-model:text-embedding-ada-002}")
//     private String embeddingModel;

//     @Value("${openai.max-tokens:1000}")
//     private int maxTokens;

//     @Value("${openai.temperature:0.7}")
//     private double temperature;

//     private static final String OPENAI_BASE_URL = "https://api.openai.com/v1";

//     private final RestTemplate restTemplate;
//     private final ObjectMapper objectMapper;

//     public OpenAiService() {
//         this.restTemplate = new RestTemplate();
//         this.objectMapper = new ObjectMapper();
//     }

//     /**
//      * Generate an embedding vector for the given text.
//      *
//      * @param text the input text
//      * @return list of doubles representing the embedding vector
//      */
//     public List<Double> createEmbedding(String text) {
//         try {
//             HttpHeaders headers = buildHeaders();

//             Map<String, Object> body = new HashMap<>();
//             body.put("model", embeddingModel);
//             body.put("input", text.length() > 8191 ? text.substring(0, 8191) : text);

//             HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

//             ResponseEntity<String> response = restTemplate.postForEntity(
//                     OPENAI_BASE_URL + "/embeddings",
//                     request,
//                     String.class
//             );

//             JsonNode root = objectMapper.readTree(response.getBody());
//             JsonNode embeddingArray = root.path("data").get(0).path("embedding");

//             List<Double> embedding = new ArrayList<>();
//             embeddingArray.forEach(node -> embedding.add(node.asDouble()));

//             return embedding;

//         } catch (Exception e) {
//             log.error("Error creating embedding: {}", e.getMessage());
//             throw new RuntimeException("Failed to create embedding: " + e.getMessage(), e);
//         }
//     }

//     /**
//      * Generate a chat completion using GPT.
//      *
//      * @param systemPrompt the system instruction
//      * @param userMessage  the user's question
//      * @return the assistant's response text
//      */
//     public String createChatCompletion(String systemPrompt, String userMessage) {
//         try {
//             HttpHeaders headers = buildHeaders();

//             List<Map<String, String>> messages = new ArrayList<>();
//             messages.add(Map.of("role", "system", "content", systemPrompt));
//             messages.add(Map.of("role", "user", "content", userMessage));

//             Map<String, Object> body = new HashMap<>();
//             body.put("model", chatModel);
//             body.put("messages", messages);
//             body.put("max_tokens", maxTokens);
//             body.put("temperature", temperature);

//             HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

//             ResponseEntity<String> response = restTemplate.postForEntity(
//                     OPENAI_BASE_URL + "/chat/completions",
//                     request,
//                     String.class
//             );

//             JsonNode root = objectMapper.readTree(response.getBody());
//             return root.path("choices").get(0).path("message").path("content").asText();

//         } catch (Exception e) {
//             log.error("Error creating chat completion: {}", e.getMessage());
//             throw new RuntimeException("Failed to get AI response: " + e.getMessage(), e);
//         }
//     }

//     /**
//      * Generate a batch of embeddings for efficiency.
//      */
//     public List<List<Double>> createEmbeddingsBatch(List<String> texts) {
//         // OpenAI supports batching up to 2048 inputs
//         try {
//             HttpHeaders headers = buildHeaders();

//             List<String> truncated = texts.stream()
//                     .map(t -> t.length() > 8191 ? t.substring(0, 8191) : t)
//                     .toList();

//             Map<String, Object> body = new HashMap<>();
//             body.put("model", embeddingModel);
//             body.put("input", truncated);

//             HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

//             ResponseEntity<String> response = restTemplate.postForEntity(
//                     OPENAI_BASE_URL + "/embeddings",
//                     request,
//                     String.class
//             );

//             JsonNode root = objectMapper.readTree(response.getBody());
//             JsonNode dataArray = root.path("data");

//             List<List<Double>> allEmbeddings = new ArrayList<>();
//             dataArray.forEach(item -> {
//                 JsonNode embArray = item.path("embedding");
//                 List<Double> emb = new ArrayList<>();
//                 embArray.forEach(node -> emb.add(node.asDouble()));
//                 allEmbeddings.add(emb);
//             });

//             return allEmbeddings;

//         } catch (Exception e) {
//             log.error("Error creating batch embeddings: {}", e.getMessage());
//             throw new RuntimeException("Failed to create batch embeddings: " + e.getMessage(), e);
//         }
//     }

//     private HttpHeaders buildHeaders() {
//         HttpHeaders headers = new HttpHeaders();
//         headers.setContentType(MediaType.APPLICATION_JSON);
//         headers.setBearerAuth(apiKey);
//         return headers;
//     }
// }
package com.ragchatbot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Service
public class OpenAiService {

    @Value("${ollama.base-url}")
    private String baseUrl;

    @Value("${ollama.model}")
    private String chatModel;

    @Value("${ollama.embedding-model}")
    private String embeddingModel;

    @Value("${ollama.temperature}")
    private double temperature;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public OpenAiService() {
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }

    // Single embedding
    public List<Double> createEmbedding(String text) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", embeddingModel);
            body.put("prompt", text);

            HttpEntity<Map<String, Object>> request =
                    new HttpEntity<>(body, buildHeaders());

            ResponseEntity<String> response =
                    restTemplate.postForEntity(
                            baseUrl + "/api/embeddings",
                            request,
                            String.class
                    );

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode arr = root.path("embedding");

            List<Double> result = new ArrayList<>();
            arr.forEach(n -> result.add(n.asDouble()));

            return result;

        } catch (Exception e) {
            log.error("Embedding error {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    // Batch embeddings
    public List<List<Double>> createEmbeddingsBatch(List<String> texts) {
        List<List<Double>> all = new ArrayList<>();

        for (String text : texts) {
            all.add(createEmbedding(text));
        }

        return all;
    }

    // Chat completion
    public String createChatCompletion(String systemPrompt, String userMessage) {
        try {
            String finalPrompt =
                    systemPrompt + "\n\nUser Question:\n" + userMessage;

            Map<String, Object> body = new HashMap<>();
            body.put("model", chatModel);
            body.put("prompt", finalPrompt);
            body.put("stream", false);
            body.put("temperature", temperature);

            HttpEntity<Map<String, Object>> request =
                    new HttpEntity<>(body, buildHeaders());

            ResponseEntity<String> response =
                    restTemplate.postForEntity(
                            baseUrl + "/api/generate",
                            request,
                            String.class
                    );

            JsonNode root = objectMapper.readTree(response.getBody());

            return root.path("response").asText();

        } catch (Exception e) {
            log.error("Chat error {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private HttpHeaders buildHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}