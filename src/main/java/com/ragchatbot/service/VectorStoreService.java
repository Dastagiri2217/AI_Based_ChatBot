package com.ragchatbot.service;

import com.ragchatbot.model.DocumentChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory vector store that performs cosine similarity search.
 * This is a lightweight alternative to Pinecone/FAISS for local use.
 * All document chunks and their embeddings are stored in memory.
 *
 * For production, swap this out with a proper vector DB like:
 * - Pinecone (cloud): io.pinecone:pinecone-client
 * - Weaviate (self-hosted): io.weaviate:client
 * - Qdrant (self-hosted): io.qdrant:client
 */
@Slf4j
@Service
public class VectorStoreService {

    @Value("${rag.top-k-results:5}")
    private int topK;

    // documentName -> list of chunks with embeddings
    private final Map<String, List<DocumentChunk>> documentStore = new ConcurrentHashMap<>();

    // flat list of all chunks for fast iteration
    private final List<DocumentChunk> allChunks = Collections.synchronizedList(new ArrayList<>());

    /**
     * Add chunks with embeddings to the store.
     */
    public void addChunks(List<DocumentChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) return;

        String docName = chunks.get(0).getDocumentName();
        documentStore.put(docName, chunks);
        allChunks.addAll(chunks);

        log.info("Added {} chunks for document '{}'. Total chunks: {}",
                chunks.size(), docName, allChunks.size());
    }

    /**
     * Search for the top-K most similar chunks to the query embedding.
     *
     * @param queryEmbedding the query vector
     * @return ordered list of most relevant chunks (highest similarity first)
     */
    public List<DocumentChunk> search(List<Double> queryEmbedding) {
        return search(queryEmbedding, topK);
    }

    public List<DocumentChunk> search(List<Double> queryEmbedding, int k) {
        if (allChunks.isEmpty()) {
            log.warn("Vector store is empty — no documents have been uploaded.");
            return Collections.emptyList();
        }

        return allChunks.stream()
                .filter(chunk -> chunk.getEmbedding() != null && !chunk.getEmbedding().isEmpty())
                .map(chunk -> Map.entry(chunk, chunk.cosineSimilarity(queryEmbedding)))
                .sorted(Map.Entry.<DocumentChunk, Double>comparingByValue().reversed())
                .limit(k)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * Remove all chunks for a specific document.
     */
    public void removeDocument(String documentName) {
        List<DocumentChunk> removed = documentStore.remove(documentName);
        if (removed != null) {
            allChunks.removeAll(removed);
            log.info("Removed document '{}' ({} chunks)", documentName, removed.size());
        }
    }

    /**
     * Clear all stored data.
     */
    public void clear() {
        documentStore.clear();
        allChunks.clear();
        log.info("Vector store cleared");
    }

    /**
     * Get all loaded document names.
     */
    public List<String> getDocumentNames() {
        return new ArrayList<>(documentStore.keySet());
    }

    /**
     * Total number of chunks across all documents.
     */
    public int getTotalChunks() {
        return allChunks.size();
    }

    /**
     * Check whether any documents have been uploaded.
     */
    public boolean hasDocuments() {
        return !allChunks.isEmpty();
    }
}
