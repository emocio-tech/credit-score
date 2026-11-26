package com.creditscore.controller.doc;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.multipart.MultipartFile;

import com.creditscore.model.PieceJointe;

import java.util.List;
import java.util.Map;

@Tag(name = "Documents", description = "OCR document processing — extracts text from images and PDFs")
public interface DocumentControllerDoc {

    @Operation(
            summary = "Extract text from a document",
            description = "Accepts a JPEG, PNG or PDF file and returns the text extracted via Tesseract OCR. The result is also logged server-side.",
            requestBody = @RequestBody(
                    required = true,
                    content = @Content(mediaType = "multipart/form-data",
                            schema = @Schema(type = "object", requiredProperties = {"file"}))
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Text extracted successfully",
                            content = @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(example = "{\"text\": \"Invoice total: 1 234,00 €\"}"))
                    ),
                    @ApiResponse(responseCode = "400", description = "Unsupported file type or missing file"),
                    @ApiResponse(responseCode = "500", description = "OCR processing failed")
            }
    )
    Map<String, String> extractText(MultipartFile file);

    @Operation(
            summary = "List expected supporting documents",
            description = "Returns the expected supporting documents (pièces jointes) for the auto and immobilier credit types.",
            responses = @ApiResponse(responseCode = "200", description = "Documents per credit type")
    )
    Map<String, List<PieceJointe>> init();
}
