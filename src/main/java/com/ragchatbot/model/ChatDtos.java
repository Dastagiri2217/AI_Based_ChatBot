package com.ragchatbot.model;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public class ChatDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatRequest {
        @NotBlank(message = "Question cannot be empty")
        private String question;
        private String sessionId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatResponse {
        private String answer;
        private List<SourceReference> sources;
        private String sessionId;
        private boolean success;
        private String error;

        public static ChatResponse error(String message) {
            return ChatResponse.builder()
                    .success(false)
                    .error(message)
                    .build();
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SourceReference {
        private String documentName;
        private int pageNumber;
        private String snippet;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UploadResponse {
        private boolean success;
        private String message;
        private String documentName;
        private int totalChunks;
        private String error;

        public static UploadResponse success(String documentName, int chunks) {
            return UploadResponse.builder()
                    .success(true)
                    .message("Document uploaded and indexed successfully!")
                    .documentName(documentName)
                    .totalChunks(chunks)
                    .build();
        }

        public static UploadResponse error(String message) {
            return UploadResponse.builder()
                    .success(false)
                    .error(message)
                    .build();
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentListResponse {
        private List<String> documents;
        private int totalChunks;
    }
}
