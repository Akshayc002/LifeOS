package com.lifeos.knowledge;

import com.lifeos.knowledge.domain.ExtractionStatus;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

/**
 * Extracts indexable plain text and metadata from uploaded documents with explicit status reporting.
 */
@Service
public class TextExtractionService {

    static final int MAX_EXTRACTED_CHARS = 200_000;

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "txt", "md", "markdown", "csv", "tsv", "json", "xml", "yaml", "yml",
            "html", "htm", "java", "ts", "tsx", "js", "jsx", "py", "sql", "sh", "log", "css"
    );

    public record ExtractionResult(
            ExtractionStatus status,
            String extractedText,
            String errorMessage,
            Integer pageCount,
            boolean isPdf
    ) {}

    public ExtractionResult extract(String filename, String contentType, byte[] bytes) {
        String ext = extensionOf(filename);
        String mime = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);

        if ("pdf".equals(ext) || mime.equals("application/pdf")) {
            return extractPdf(bytes);
        }

        if ("docx".equals(ext)
                || mime.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            return extractDocx(bytes);
        }

        if (mime.startsWith("text/")
                || mime.equals("application/json")
                || mime.equals("application/xml")
                || TEXT_EXTENSIONS.contains(ext)) {
            return extractPlainText(bytes);
        }

        return new ExtractionResult(
                ExtractionStatus.UNSUPPORTED,
                null,
                "Text extraction is not supported for this file format; original file is preserved.",
                null,
                false
        );
    }

    private ExtractionResult extractPdf(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            int pages = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            String raw = stripper.getText(document);
            String cleaned = raw == null ? "" : raw.trim();
            if (cleaned.isEmpty()) {
                return new ExtractionResult(
                        ExtractionStatus.PARTIAL,
                        null,
                        "PDF contains no selectable text (likely scanned images).",
                        pages,
                        true
                );
            }
            if (cleaned.length() > MAX_EXTRACTED_CHARS) {
                return new ExtractionResult(
                        ExtractionStatus.PARTIAL,
                        cleaned.substring(0, MAX_EXTRACTED_CHARS),
                        "Extracted text truncated at " + MAX_EXTRACTED_CHARS + " characters.",
                        pages,
                        true
                );
            }
            return new ExtractionResult(ExtractionStatus.EXTRACTED, cleaned, null, pages, true);
        } catch (IOException ex) {
            return new ExtractionResult(
                    ExtractionStatus.FAILED,
                    null,
                    "PDF text extraction failed: " + ex.getMessage(),
                    null,
                    true
            );
        }
    }

    private ExtractionResult extractDocx(byte[] bytes) {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    byte[] xmlBytes = zis.readAllBytes();
                    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                    factory.setNamespaceAware(true);
                    Document doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xmlBytes));
                    NodeList paragraphs = doc.getElementsByTagNameNS("*", "p");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < paragraphs.getLength(); i++) {
                        String text = paragraphs.item(i).getTextContent();
                        if (text != null && !text.isBlank()) {
                            if (!sb.isEmpty()) {
                                sb.append('\n');
                            }
                            sb.append(text.trim());
                        }
                    }
                    String cleaned = sb.toString().trim();
                    if (cleaned.isEmpty()) {
                        return new ExtractionResult(
                                ExtractionStatus.PARTIAL,
                                null,
                                "DOCX document contained no readable text paragraphs.",
                                null,
                                false
                        );
                    }
                    if (cleaned.length() > MAX_EXTRACTED_CHARS) {
                        return new ExtractionResult(
                                ExtractionStatus.PARTIAL,
                                cleaned.substring(0, MAX_EXTRACTED_CHARS),
                                "Extracted text truncated at " + MAX_EXTRACTED_CHARS + " characters.",
                                null,
                                false
                        );
                    }
                    return new ExtractionResult(ExtractionStatus.EXTRACTED, cleaned, null, null, false);
                }
            }
            return new ExtractionResult(
                    ExtractionStatus.FAILED,
                    null,
                    "Invalid DOCX archive: missing word/document.xml.",
                    null,
                    false
            );
        } catch (Exception ex) {
            return new ExtractionResult(
                    ExtractionStatus.FAILED,
                    null,
                    "DOCX text extraction failed: " + ex.getMessage(),
                    null,
                    false
            );
        }
    }

    private ExtractionResult extractPlainText(byte[] bytes) {
        for (int i = 0; i < Math.min(bytes.length, 4096); i++) {
            if (bytes[i] == 0) {
                return new ExtractionResult(
                        ExtractionStatus.UNSUPPORTED,
                        null,
                        "Binary content detected; text extraction skipped.",
                        null,
                        false
                );
            }
        }
        String text = new String(bytes, StandardCharsets.UTF_8).trim();
        if (text.isEmpty()) {
            return new ExtractionResult(
                    ExtractionStatus.PARTIAL,
                    null,
                    "Uploaded file is empty.",
                    null,
                    false
            );
        }
        if (text.length() > MAX_EXTRACTED_CHARS) {
            return new ExtractionResult(
                    ExtractionStatus.PARTIAL,
                    text.substring(0, MAX_EXTRACTED_CHARS),
                    "Extracted text truncated at " + MAX_EXTRACTED_CHARS + " characters.",
                    null,
                    false
            );
        }
        return new ExtractionResult(ExtractionStatus.EXTRACTED, text, null, null, false);
    }

    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
