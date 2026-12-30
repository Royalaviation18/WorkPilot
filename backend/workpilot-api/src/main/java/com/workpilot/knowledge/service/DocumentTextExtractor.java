package com.workpilot.knowledge.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

/**
 * Extracts normalized plain text from supported workspace document formats.
 */
@Component
public class DocumentTextExtractor {

    private static final Set<String> PLAIN_TEXT_EXTENSIONS = Set.of("txt", "md", "markdown", "csv", "json");

    public String extract(String filename, String contentType, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalStateException("Document file content is empty");
        }

        String extension = extractExtension(filename);
        String normalizedType = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);

        String rawText;
        if ("pdf".equals(extension) || "application/pdf".equals(normalizedType)) {
            rawText = extractPdf(bytes);
        } else if ("docx".equals(extension)
                || "application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(normalizedType)) {
            rawText = extractDocx(bytes);
        } else if ("doc".equals(extension) || "application/msword".equals(normalizedType)) {
            rawText = extractDoc(bytes);
        } else if (PLAIN_TEXT_EXTENSIONS.contains(extension) || normalizedType.startsWith("text/")
                || "application/json".equals(normalizedType)) {
            rawText = extractPlainText(bytes);
        } else {
            throw new IllegalStateException("Unsupported document format for text extraction: " + filename);
        }

        String normalized = normalizeText(rawText);
        if (normalized.isBlank()) {
            throw new IllegalStateException("No extractable text found in document");
        }
        return normalized;
    }

    private String extractPdf(byte[] bytes) {
        try (PDDocument pdf = Loader.loadPDF(bytes)) {
            if (pdf.isEncrypted()) {
                throw new IllegalStateException("Encrypted PDF documents are not supported");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(pdf);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to extract text from PDF document", ex);
        }
    }

    private String extractDocx(byte[] bytes) {
        try (ByteArrayInputStream stream = new ByteArrayInputStream(bytes);
             XWPFDocument doc = new XWPFDocument(stream);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Failed to extract text from DOCX document", ex);
        }
    }

    private String extractDoc(byte[] bytes) {
        try (ByteArrayInputStream stream = new ByteArrayInputStream(bytes);
             HWPFDocument doc = new HWPFDocument(stream);
             WordExtractor extractor = new WordExtractor(doc)) {
            return extractor.getText();
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Failed to extract text from DOC document", ex);
        }
    }

    private String extractPlainText(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        return text;
    }

    private static String normalizeText(String raw) {
        if (raw == null) {
            return "";
        }
        return raw
                .replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[ \\t\\x0B\\f]+", " ")
                .replaceAll(" *\\n *", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private static String extractExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }
}
