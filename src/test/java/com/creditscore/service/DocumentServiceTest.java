package com.creditscore.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.springframework.ai.chat.messages.Message;

import static org.mockito.ArgumentMatchers.any;
import org.springframework.web.multipart.MultipartFile;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private ChatClient chatClient;
    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    private DocumentService documentService;

    @BeforeEach
    void setUp() {
        documentService = new DocumentService(chatClient);
    }

    private void mockChatChain(String response) {
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.messages((Message) any())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.content()).thenReturn(response);
    }

    private byte[] createPdf(int pageCount) throws IOException {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pageCount; i++) {
                doc.addPage(new PDPage());
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void extractText_image_returnsOcrResult() throws IOException {
        mockChatChain("extracted text");
        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.png", "image/png", new byte[]{1, 2, 3});

        String result = documentService.extractText(file);

        assertThat(result).isEqualTo("extracted text");
    }

    @Test
    void extractText_pdfSinglePage_returnsOcrResult() throws IOException {
        mockChatChain("page one text");
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", createPdf(1));

        String result = documentService.extractText(file);

        assertThat(result).isEqualTo("page one text");
    }

    @Test
    void extractText_pdfMultiplePages_joinedWithPageBreak() throws IOException {
        mockChatChain("page text");
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", createPdf(2));

        String result = documentService.extractText(file);

        assertThat(result).isEqualTo("page text\n\n--- Page break ---\n\npage text");
    }

    @Test
    void extractText_pdfZeroPages_returnsEmptyString() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.pdf", "application/pdf", createPdf(0));

        String result = documentService.extractText(file);

        assertThat(result).isEmpty();
    }

    @Test
    void extractText_nullContentType_throwsRuntimeException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "unknown", null, new byte[]{1, 2, 3});

        assertThatThrownBy(() -> documentService.extractText(file))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void extractText_ioException_wrapsInRuntimeException() {
        MultipartFile file = new MockMultipartFile("file", "test.png", "image/jpeg", new byte[0]) {
            @Override
            public byte[] getBytes() throws IOException {
                throw new IOException("disk error");
            }
        };

        assertThatThrownBy(() -> documentService.extractText(file))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("OCR processing failed");
    }
}
