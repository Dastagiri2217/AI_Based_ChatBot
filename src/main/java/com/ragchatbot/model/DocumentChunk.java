package com.ragchatbot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Represents a chunk of text extracted from a PDF document,
 * along with its vector embedding for semantic search.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentChunk {

    private String id;
    private String documentName;
    private String content;
    private int chunkIndex;
    private int pageNumber;
    private List<Double> embedding;

    /**
     * Compute cosine similarity between this chunk's embedding and a query embedding.
     *
     * @param queryEmbedding the query vector
     * @return cosine similarity score between -1 and 1
     */
    public double cosineSimilarity(List<Double> queryEmbedding) {
        if (this.embedding == null || queryEmbedding == null
                || this.embedding.size() != queryEmbedding.size()) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < this.embedding.size(); i++) {
            double a = this.embedding.get(i);
            double b = queryEmbedding.get(i);
            dotProduct += a * b;
            normA += a * a;
            normB += b * b;
        }

        if (normA == 0.0 || normB == 0.0) return 0.0;
        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
