package com.example.excelbulkupload.controller;

import com.example.excelbulkupload.dto.ImportResult;
import com.example.excelbulkupload.service.ExcelImportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/admin/bulk-import")
public class AdminBulkImportController {

    @Autowired
    private ExcelImportService excelImportService;

    /** Phase 1: JPA save() - 단건 저장 */
    @PostMapping("/courses/basic")
    public ResponseEntity<ImportResult> importBasic(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(excelImportService.importBasic(file));
    }

    /** Phase 2: JPA saveAll() + Batch */
    @PostMapping("/courses/batch")
    public ResponseEntity<ImportResult> importBatch(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(excelImportService.importBatch(file));
    }

    /** Phase 3: JDBC batchUpdate() */
    @PostMapping("/courses/jdbc")
    public ResponseEntity<ImportResult> importJdbc(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(excelImportService.importJdbc(file));
    }
}
