package com.lifeos.export.web;

import com.lifeos.export.CoreExportService;
import com.lifeos.identity.security.CurrentUserResolver;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Core data export endpoints returning portable JSON, CSV, and ZIP archives.
 */
@RestController
@RequestMapping("/api/v1/export")
public class ExportController {

    private static final MediaType APPLICATION_ZIP = MediaType.parseMediaType("application/zip");
    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final CoreExportService exportService;

    public ExportController(CoreExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/core.json")
    public ResponseEntity<byte[]> exportCoreJson(Authentication authentication) {
        var user = CurrentUserResolver.require(authentication);
        byte[] bytes = exportService.exportCoreJson(user.getUserId());
        return attachmentResponse("lifeos-core-" + LocalDate.now(ZoneOffset.UTC) + ".json", MediaType.APPLICATION_JSON, bytes);
    }

    @GetMapping("/tasks.csv")
    public ResponseEntity<byte[]> exportTasksCsv(Authentication authentication) {
        var user = CurrentUserResolver.require(authentication);
        byte[] bytes = exportService.exportTasksCsv(user.getUserId());
        return attachmentResponse("lifeos-tasks-" + LocalDate.now(ZoneOffset.UTC) + ".csv", TEXT_CSV, bytes);
    }

    @GetMapping("/core.zip")
    public ResponseEntity<byte[]> exportCoreZip(Authentication authentication) {
        var user = CurrentUserResolver.require(authentication);
        byte[] bytes = exportService.exportCoreZip(user.getUserId());
        return attachmentResponse("lifeos-export-" + LocalDate.now(ZoneOffset.UTC) + ".zip", APPLICATION_ZIP, bytes);
    }

    private static ResponseEntity<byte[]> attachmentResponse(String filename, MediaType contentType, byte[] body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentType(contentType);
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(body);
    }
}
