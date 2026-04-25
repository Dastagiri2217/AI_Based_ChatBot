package com.ragchatbot.service;

import com.ragchatbot.model.DocumentChunk;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
/**
 * Parses PDF files using Apache PDFBox and splits text into overlapping chunks.
 */
@Slf4j
@Service
public class PdfParsingService {

    @Value("${rag.chunk-size:500}")
    private int chunkSize;

    @Value("${rag.chunk-overlap:50}")
    private int chunkOverlap;

    /**
     * Parse a PDF file and split into text chunks.
     *
     * @param file the uploaded PDF file
     * @return list of DocumentChunk objects (without embeddings yet)
     */
    public List<DocumentChunk> parsePdf(MultipartFile file) throws IOException {
        log.info("Parsing PDF: {}", file.getOriginalFilename());

        List<DocumentChunk> chunks = new ArrayList<>();
        String documentName = file.getOriginalFilename();

        try (PDDocument document =
         Loader.loadPDF(file.getInputStream().readAllBytes())) {
            int totalPages = document.getNumberOfPages();
            log.info("PDF has {} pages", totalPages);

            PDFTextStripper stripper = new PDFTextStripper();

            // Extract text page by page
            for (int page = 1; page <= totalPages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document).trim();

                if (!pageText.isEmpty()) {
                    List<String> pageChunks = splitIntoChunks(pageText);
                    for (int i = 0; i < pageChunks.size(); i++) {
                        DocumentChunk chunk = DocumentChunk.builder()
                                .id(UUID.randomUUID().toString())
                                .documentName(documentName)
                                .content(pageChunks.get(i))
                                .chunkIndex(chunks.size())
                                .pageNumber(page)
                                .build();
                        chunks.add(chunk);
                    }
                }
            }
        }

        log.info("Extracted {} chunks from {}", chunks.size(), documentName);
        return chunks;
    }

    /**
     * Split text into overlapping chunks for better context retrieval.
     */
    private List<String> splitIntoChunks(String text) {
        List<String> chunks = new ArrayList<>();

        // Clean up whitespace
        text = text.replaceAll("\\s+", " ").trim();

        if (text.length() <= chunkSize) {
            chunks.add(text);
            return chunks;
        }

        // Split by sentences first for natural boundaries
        String[] sentences = text.split("(?<=[.!?])\\s+");
        StringBuilder currentChunk = new StringBuilder();

        for (String sentence : sentences) {
            if (currentChunk.length() + sentence.length() > chunkSize && currentChunk.length() > 0) {
                chunks.add(currentChunk.toString().trim());

                // Keep overlap: retain the last part of current chunk
                String overlap = getOverlapText(currentChunk.toString());
                currentChunk = new StringBuilder(overlap);
            }
            currentChunk.append(sentence).append(" ");
        }

        // Add remaining text
        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    /**
     * Get the last N characters as overlap for the next chunk.
     */
    private String getOverlapText(String text) {
        if (text.length() <= chunkOverlap) {
            return text;
        }
        return text.substring(text.length() - chunkOverlap) + " ";
    }
}
