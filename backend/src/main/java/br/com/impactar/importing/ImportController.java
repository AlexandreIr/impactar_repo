package br.com.impactar.importing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import br.com.impactar.importing.dto.ImportPreview;
import br.com.impactar.importing.dto.OrganizationImportResult;
import br.com.impactar.importing.dto.UserImportResult;
import br.com.impactar.shared.ApiException;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Importação CSV (S2-02). Somente ADMIN (regra /admin/** no SecurityConfig).
 * Upload multipart (campo "file", até 2 MB). Sem CSRF: o cookie de sessão é SameSite=Lax,
 * então um formulário de outro site não envia a sessão num POST.
 *
 * GET  /api/admin/imports/templates/{organization|users} -> CSV modelo
 * POST /api/admin/imports/organization/preview            -> prévia, nada é gravado
 * POST /api/admin/imports/organization/confirm            -> grava tudo ou nada (422 com erros)
 * POST /api/admin/imports/users/preview                   -> prévia, nada é gravado
 * POST /api/admin/imports/users/confirm                   -> grava tudo ou nada (422 com erros)
 */
@RestController
@RequestMapping("/admin/imports")
public class ImportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final OrganizationImportService organizationImportService;
    private final UserImportService userImportService;

    public ImportController(OrganizationImportService organizationImportService, UserImportService userImportService) {
        this.organizationImportService = organizationImportService;
        this.userImportService = userImportService;
    }

    @GetMapping("/templates/{type}")
    public ResponseEntity<byte[]> template(@PathVariable("type") String type) {
        return switch (type) {
            case "organization" -> csv("modelo-estrutura.csv", OrganizationImportService.template());
            case "users" -> csv("modelo-usuarios.csv", UserImportService.template());
            default -> throw ApiException.notFound("Modelo não encontrado.");
        };
    }

    @PostMapping("/organization/preview")
    public ImportPreview previewOrganization(@RequestParam("file") MultipartFile file) {
        return organizationImportService.preview(bytes(file));
    }

    @PostMapping("/organization/confirm")
    public OrganizationImportResult confirmOrganization(@RequestParam("file") MultipartFile file) {
        return organizationImportService.confirm(bytes(file));
    }

    @PostMapping("/users/preview")
    public ImportPreview previewUsers(@RequestParam("file") MultipartFile file) {
        return userImportService.preview(bytes(file));
    }

    @PostMapping("/users/confirm")
    public UserImportResult confirmUsers(@RequestParam("file") MultipartFile file) {
        return userImportService.confirm(bytes(file));
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("Não foi possível ler o arquivo. Tente enviar de novo.");
        }
    }

    private static ResponseEntity<byte[]> csv(String filename, byte[] content) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(content);
    }
}
