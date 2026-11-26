package com.creditscore.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class DocumentService {

    private static final Logger log = LogManager.getLogger(DocumentService.class);

    private static final MimeType IMAGE_PNG = MimeType.valueOf(MediaType.IMAGE_PNG_VALUE);

    private static final String OCR_PROMPT = """
            Extract all fields and values from this document image.
            Return the result as YAML only — no markdown fences, no commentary.
            Use snake_case keys. Example format:
            last_name: Dupont
            first_name: Jean
            date_of_birth: 1985-03-22
            """;

    private final ChatClient chatClient;

    public DocumentService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String extractText(MultipartFile file) {
        log.info("Starting OCR processing for file: {} (type: {}, size: {} bytes)",
                file.getOriginalFilename(), file.getContentType(), file.getSize());

        try {
            String text = MediaType.APPLICATION_PDF_VALUE.equals(file.getContentType())
                    ? extractFromPdf(file)
                    : extractFromImage(file);

            log.info("OCR result for [{}]:\n{}", file.getOriginalFilename(), text);
            return text;
        } catch (IOException e) {
            log.error("OCR processing failed for file: {}", file.getOriginalFilename(), e);
            throw new RuntimeException("OCR processing failed: " + e.getMessage(), e);
        }
    }

    private String extractFromImage(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        MimeType mimeType = Optional.ofNullable(file.getContentType())
                .map(MimeType::valueOf)
                .orElseThrow(RuntimeException::new);
        return callVisionModel(bytes, mimeType);
    }

    private String extractFromPdf(MultipartFile file) throws IOException {
        List<String> pageTexts = new ArrayList<>();

        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDFRenderer renderer = new PDFRenderer(document);
            for (int page = 0; page < document.getNumberOfPages(); page++) {
                BufferedImage image = renderer.renderImageWithDPI(page, 300);
                byte[] pngBytes = toPngBytes(image);
                String pageText = callVisionModel(pngBytes, IMAGE_PNG);
                log.debug("Page {}/{} extracted {} characters",
                        page + 1, document.getNumberOfPages(), pageText.length());
                pageTexts.add(pageText);
            }
        }

        return String.join("\n\n--- Page break ---\n\n", pageTexts);
    }

    private String callVisionModel(byte[] imageBytes, MimeType mimeType) {
        Media media = new Media(mimeType, new ByteArrayResource(imageBytes));
        UserMessage message = UserMessage.builder()
                .text(OCR_PROMPT)
                .media(media)
                .build();
        return chatClient.prompt()
                .messages(message)
                .call()
                .content();
    }

    private byte[] toPngBytes(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
