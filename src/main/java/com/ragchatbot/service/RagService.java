package com.ragchatbot.service;

import com.ragchatbot.model.ChatDtos.*;
import com.ragchatbot.model.DocumentChunk;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Orchestrates the full RAG pipeline:
 * 1. Upload: PDF → parse → chunk → embed → store
 * 2. Query:  question → embed → retrieve top-K → build prompt → LLM → answer
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagService {

    private final PdfParsingService pdfParsingService;
    private final OpenAiService openAiService;
    private final VectorStoreService vectorStoreService;

    @Value("${rag.top-k-results:5}")
    private int topK;

    /**
     * Process an uploaded PDF: parse → chunk → embed → index.
     */
    public UploadResponse processDocument(MultipartFile file) {
        try {
            log.info("Processing document: {}", file.getOriginalFilename());

            // Step 1: Parse PDF into chunks
            List<DocumentChunk> chunks = pdfParsingService.parsePdf(file);

            if (chunks.isEmpty()) {
                return UploadResponse.error("No text content found in the PDF.");
            }

            // Step 2: Generate embeddings in batches of 20 to stay within rate limits
            log.info("Generating embeddings for {} chunks...", chunks.size());
            List<String> texts = chunks.stream()
                    .map(DocumentChunk::getContent)
                    .collect(Collectors.toList());

            int batchSize = 20;
            int totalBatches = (int) Math.ceil((double) texts.size() / batchSize);

            for (int b = 0; b < totalBatches; b++) {
                int from = b * batchSize;
                int to = Math.min(from + batchSize, texts.size());

                List<String> batchTexts = texts.subList(from, to);
                List<List<Double>> batchEmbeddings = openAiService.createEmbeddingsBatch(batchTexts);

                for (int i = 0; i < batchEmbeddings.size(); i++) {
                    chunks.get(from + i).setEmbedding(batchEmbeddings.get(i));
                }

                log.debug("Embedded batch {}/{}", b + 1, totalBatches);
            }

            // Step 3: Store in vector store
            vectorStoreService.addChunks(chunks);

            log.info("Document '{}' indexed with {} chunks", file.getOriginalFilename(), chunks.size());
            return UploadResponse.success(file.getOriginalFilename(), chunks.size());

        } catch (IOException e) {
            log.error("Failed to parse PDF: {}", e.getMessage());
            return UploadResponse.error("Failed to read PDF: " + e.getMessage());
        } catch (Exception e) {
            log.error("Failed to process document: {}", e.getMessage());
            return UploadResponse.error("Failed to process document: " + e.getMessage());
        }
    }

    /**
     * Answer a user question using the RAG pipeline.
     */
    public ChatResponse chat(ChatRequest request) {
        try {
            if (!vectorStoreService.hasDocuments()) {
                return ChatResponse.builder()
                        .success(false)
                        .error("No documents have been uploaded yet. Please upload a PDF first.")
                        .build();
            }

            String question = request.getQuestion();
            log.info("Processing question: {}", question);

            // Step 1: Embed the question
            List<Double> questionEmbedding = openAiService.createEmbedding(question);

            // Step 2: Retrieve top-K relevant chunks
            List<DocumentChunk> relevantChunks = vectorStoreService.search(questionEmbedding, topK);

            if (relevantChunks.isEmpty()) {
                return ChatResponse.builder()
                        .success(false)
                        .error("Could not find relevant context in the uploaded documents.")
                        .build();
            }

            // Step 3: Build context and prompt
            String context = buildContext(relevantChunks);
            String systemPrompt = buildSystemPrompt(context);

            // Step 4: Get LLM answer
            String answer = openAiService.createChatCompletion(systemPrompt, question);

            // Step 5: Build source references
            List<SourceReference> sources = buildSourceReferences(relevantChunks);

            log.info("Generated answer for question: {}", question);
            return ChatResponse.builder()
                    .answer(answer)
                    .sources(sources)
                    .sessionId(request.getSessionId())
                    .success(true)
                    .build();

        } catch (Exception e) {
            log.error("Error processing chat request: {}", e.getMessage());
            return ChatResponse.error("An error occurred: " + e.getMessage());
        }
    }

    private String buildContext(List<DocumentChunk> chunks) {
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = chunks.get(i);
            context.append(String.format("[Source %d: %s, Page %d]\n%s\n\n",
                    i + 1,
                    chunk.getDocumentName(),
                    chunk.getPageNumber(),
                    chunk.getContent()));
        }
        return context.toString().trim();
    }

    private String buildSystemPrompt(String context) {
        return """
                You are a helpful AI assistant that answers questions based on provided document context.
                
                INSTRUCTIONS:
                - Answer ONLY based on the provided context below.
                - If the answer is not found in the context, say "I couldn't find relevant information in the uploaded documents."
                - Be concise but thorough. Use bullet points when listing multiple items.
                - Reference the source document and page number when possible.
                - Do not make up information not present in the context.
                
                CONTEXT:
                """ + context;
    }

    private List<SourceReference> buildSourceReferences(List<DocumentChunk> chunks) {
        List<SourceReference> sources = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            String snippet = chunk.getContent().length() > 200
                    ? chunk.getContent().substring(0, 200) + "..."
                    : chunk.getContent();

            sources.add(SourceReference.builder()
                    .documentName(chunk.getDocumentName())
                    .pageNumber(chunk.getPageNumber())
                    .snippet(snippet)
                    .build());
        }
        return sources;
    }

    /**
     * Remove a document from the index.
     */
    public void removeDocument(String documentName) {
        vectorStoreService.removeDocument(documentName);
    }

    /**
     * List all indexed documents.
     */
    public DocumentListResponse listDocuments() {
        return DocumentListResponse.builder()
                .documents(vectorStoreService.getDocumentNames())
                .totalChunks(vectorStoreService.getTotalChunks())
                .build();
    }
}
