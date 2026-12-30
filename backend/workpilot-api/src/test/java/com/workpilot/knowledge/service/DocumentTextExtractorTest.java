package com.workpilot.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;

class DocumentTextExtractorTest {

    private final DocumentTextExtractor extractor = new DocumentTextExtractor();

    @Test
    void extractsAndNormalizesMarkdownWithUtf8Bom() {
        byte[] bytes = "\uFEFF# WorkPilot\r\n\r\n\r\nSpring   Boot   RAG".getBytes(StandardCharsets.UTF_8);

        String result = extractor.extract("guide.md", "text/markdown", bytes);

        assertThat(result).isEqualTo("# WorkPilot\n\nSpring Boot RAG");
    }

    @Test
    void extractsTextFromPdfDocument() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("WorkPilot PDF Architecture");
                content.endText();
            }
            pdf.save(out);
        }

        String result = extractor.extract("arch.pdf", "application/pdf", out.toByteArray());

        assertThat(result).contains("WorkPilot PDF Architecture");
    }

    @Test
    void extractsTextFromDocxDocument() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XWPFDocument docx = new XWPFDocument()) {
            XWPFParagraph paragraph = docx.createParagraph();
            paragraph.createRun().setText("WorkPilot DOCX Specification");
            docx.write(out);
        }

        String result = extractor.extract(
                "spec.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                out.toByteArray()
        );

        assertThat(result).contains("WorkPilot DOCX Specification");
    }

    @Test
    void rejectsBlankOrEmptyPayloads() {
        assertThatThrownBy(() -> extractor.extract("empty.txt", "text/plain", new byte[0]))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty");

        assertThatThrownBy(() -> extractor.extract("blank.txt", "text/plain", "   \n  ".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No extractable text");
    }
}
