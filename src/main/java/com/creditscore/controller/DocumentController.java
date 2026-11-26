package com.creditscore.controller;

import com.creditscore.chat.TypeCredit;
import com.creditscore.controller.doc.DocumentControllerDoc;
import com.creditscore.model.PieceJointe;
import com.creditscore.service.DocumentService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class DocumentController implements DocumentControllerDoc {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            MediaType.IMAGE_JPEG_VALUE,
            MediaType.IMAGE_PNG_VALUE,
            MediaType.APPLICATION_PDF_VALUE
    );

    // Pièces communes aux deux types de crédit
    private static final PieceJointe IDENTITE = new PieceJointe("identite", "Pièce d'identité", 1, true);
    private static final PieceJointe REVENUS_SALARIE =
            new PieceJointe("revenus_salarie", "Bulletins de salaire des 3 derniers mois", 3, true);
    private static final PieceJointe IMPOSITION = new PieceJointe("imposition", "Dernier avis d'imposition", 1, true);
    private static final PieceJointe RELEVES =
            new PieceJointe("releves", "Relevés de compte des 3 derniers mois", 3, true);

    private static final List<PieceJointe> PIECES_AUTO = List.of(
            IDENTITE,
            new PieceJointe("domicile", "Justificatif de domicile", 1, true),
            REVENUS_SALARIE,
            IMPOSITION,
            RELEVES,
            new PieceJointe("rib", "RIB", 1, true),
            new PieceJointe("achat_vehicule", "Bon de commande, devis ou facture du véhicule", 1, true),
            new PieceJointe("carte_grise", "Carte grise", 1, false)
    );

    private static final List<PieceJointe> PIECES_IMMOBILIER = List.of(
            IDENTITE,
            REVENUS_SALARIE,
            IMPOSITION,
            RELEVES,
            new PieceJointe("apport", "Justificatif d'apport", 1, true),
            new PieceJointe("compromis_vente", "Compromis de vente", 1, false)
    );

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping("/documents/init")
    public Map<String, List<PieceJointe>> init() {
        return Map.of(
                TypeCredit.AUTO.name().toLowerCase(), PIECES_AUTO,
                TypeCredit.IMMOBILIER.name().toLowerCase(), PIECES_IMMOBILIER);
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> extractText(@RequestParam("file") MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "Unsupported file type: %s. Accepted types: jpeg, png, pdf.".formatted(contentType));
        }
        String text = documentService.extractText(file);
        return Map.of("text", text);
    }
}
