package com.lifeos.knowledge;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifeos.knowledge.domain.ExtractionStatus;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

class TextExtractionServiceTest {

    private final TextExtractionService service = new TextExtractionService();

    @Test
    void extractsPdfTextAndPageCount() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("LifeOS Architecture Research Notes");
                cs.endText();
            }
            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        var result = service.extract("architecture.pdf", "application/pdf", pdfBytes);
        assertThat(result.status()).isEqualTo(ExtractionStatus.EXTRACTED);
        assertThat(result.isPdf()).isTrue();
        assertThat(result.pageCount()).isEqualTo(1);
        assertThat(result.extractedText()).contains("LifeOS Architecture Research Notes");
    }

    @Test
    void extractsMarkdownAndFlagsUnsupportedBinary() {
        var md = service.extract("notes.md", "text/markdown", "# Heading\nBody text".getBytes(StandardCharsets.UTF_8));
        assertThat(md.status()).isEqualTo(ExtractionStatus.EXTRACTED);
        assertThat(md.extractedText()).contains("# Heading");

        var png = service.extract("diagram.png", "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x00, 0x01});
        assertThat(png.status()).isEqualTo(ExtractionStatus.UNSUPPORTED);
        assertThat(png.extractedText()).isNull();
        assertThat(png.errorMessage()).isNotBlank();
    }
}
