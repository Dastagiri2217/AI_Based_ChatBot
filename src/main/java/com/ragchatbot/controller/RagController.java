package com.ragchatbot.controller;

import com.ragchatbot.model.ChatDtos.*;
import com.ragchatbot.service.RagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * REST API endpoints:
 *
 * POST /api/upload           - Upload and index a PDF
 * POST /api/chat             - Ask a question about indexed documents
 * GET  /api/documents        - List all indexed documents
 * DELETE /api/documents/{name} - Remove a document
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class RagController {

    private final RagService ragService;

    /**
     * Upload and index a PDF document.
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponse> uploadDocument(
            @RequestParam("file") MultipartFile file) {

        log.info("Upload request: {}", file.getOriginalFilename());

        if (file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(UploadResponse.error("No file provided."));
        }

        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".pdf")) {
            return ResponseEntity.badRequest()
                    .body(UploadResponse.error("Only PDF files are supported."));
        }

        UploadResponse response = ragService.processDocument(file);

        if (response.isSuccess()) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Ask a question about the uploaded documents.
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        log.info("Chat request: {}", request.getQuestion());

        ChatResponse response = ragService.chat(request);

        if (response.isSuccess()) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.ok(response); // Return 200 with error in body for frontend handling
        }
    }

    /**
     * Get a list of all indexed documents.
     */
    @GetMapping("/documents")
    public ResponseEntity<DocumentListResponse> listDocuments() {
        return ResponseEntity.ok(ragService.listDocuments());
    }

    /**
     * Remove a specific document from the index.
     */
    @DeleteMapping("/documents/{documentName}")
    public ResponseEntity<Void> removeDocument(@PathVariable String documentName) {
        ragService.removeDocument(documentName);
        return ResponseEntity.noContent().build();
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("RAG Chatbot is running!");
    }
}
