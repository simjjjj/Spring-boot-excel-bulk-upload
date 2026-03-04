package com.example.excelbulkupload.service;

import com.example.excelbulkupload.dto.ImportResult;
import com.example.excelbulkupload.entity.Course;
import com.example.excelbulkupload.repository.CourseRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class ExcelImportService {

    private static final Logger log = LoggerFactory.getLogger(ExcelImportService.class);
    private static final int BATCH_SIZE = 500;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // -------------------------------------------------------
    // Phase 1: JPA save() - 단건 저장
    // 매 row마다 INSERT 1회 실행 → DB 왕복 N번
    // -------------------------------------------------------
    @Transactional
    public ImportResult importBasic(MultipartFile file) {
        log.info("[Phase 1] 단건 save() 시작");
        long start = System.currentTimeMillis();
        ImportResult result = new ImportResult();

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            result.setTotalRows(sheet.getPhysicalNumberOfRows() - 1);
            int success = 0, fail = 0;

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                try {
                    courseRepository.save(parseRow(row));
                    success++;
                } catch (Exception e) {
                    fail++;
                    result.addError(i + 1, e.getMessage());
                }
            }

            result.setSuccessCount(success);
            result.setFailureCount(fail);
            result.setProcessingTimeMs(System.currentTimeMillis() - start);
            log.info("[Phase 1] 완료 - {}건, {}ms", success, result.getProcessingTimeMs());
            return result;

        } catch (IOException e) {
            throw new RuntimeException("엑셀 파일 처리 오류", e);
        }
    }

    // -------------------------------------------------------
    // Phase 2: JPA saveAll() + Batch
    // IDENTITY 전략 사용 시 Hibernate가 배치를 비활성화하므로
    // 실제로는 Phase 1과 거의 동일한 성능
    // -------------------------------------------------------
    @Transactional
    public ImportResult importBatch(MultipartFile file) {
        log.info("[Phase 2] saveAll() Batch 시작");
        long start = System.currentTimeMillis();
        ImportResult result = new ImportResult();

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            result.setTotalRows(sheet.getPhysicalNumberOfRows() - 1);
            List<Course> batch = new ArrayList<>();
            int success = 0;

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                batch.add(parseRow(row));
                if (batch.size() >= BATCH_SIZE) {
                    courseRepository.saveAll(batch);
                    success += batch.size();
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                courseRepository.saveAll(batch);
                success += batch.size();
            }

            result.setSuccessCount(success);
            result.setProcessingTimeMs(System.currentTimeMillis() - start);
            log.info("[Phase 2] 완료 - {}건, {}ms", success, result.getProcessingTimeMs());
            return result;

        } catch (IOException e) {
            throw new RuntimeException("엑셀 파일 처리 오류", e);
        }
    }

    // -------------------------------------------------------
    // Phase 3: JDBC batchUpdate()
    // JPA/Hibernate 우회 → PreparedStatement로 N개 묶어서 한 번에 전송
    // DB 왕복 횟수: N건 / BATCH_SIZE
    //
    // 주의: 영속성 컨텍스트를 우회하므로 이후 JPA 조회 시
    //       1차 캐시 불일치 가능 → 필요 시 entityManager.clear() 처리
    // -------------------------------------------------------
    @Transactional
    public ImportResult importJdbc(MultipartFile file) {
        log.info("[Phase 3] JDBC batchUpdate() 시작");
        long start = System.currentTimeMillis();
        ImportResult result = new ImportResult();

        String sql = "INSERT INTO courses (title, description, category, instructor, difficulty, duration, thumbnail, display_order, created_at, updated_at) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, 0, NOW(), NOW())";

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            result.setTotalRows(sheet.getPhysicalNumberOfRows() - 1);
            List<Course> batch = new ArrayList<>();
            int success = 0;

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                batch.add(parseRow(row));
                if (batch.size() >= BATCH_SIZE) {
                    jdbcTemplate.batchUpdate(sql, batch, batch.size(), (ps, c) -> {
                        ps.setString(1, c.getTitle());
                        ps.setString(2, c.getDescription());
                        ps.setString(3, c.getCategory());
                        ps.setString(4, c.getInstructor());
                        ps.setString(5, c.getDifficulty());
                        ps.setString(6, c.getDuration());
                        ps.setString(7, c.getThumbnail());
                    });
                    success += batch.size();
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                jdbcTemplate.batchUpdate(sql, batch, batch.size(), (ps, c) -> {
                    ps.setString(1, c.getTitle());
                    ps.setString(2, c.getDescription());
                    ps.setString(3, c.getCategory());
                    ps.setString(4, c.getInstructor());
                    ps.setString(5, c.getDifficulty());
                    ps.setString(6, c.getDuration());
                    ps.setString(7, c.getThumbnail());
                });
                success += batch.size();
            }

            result.setSuccessCount(success);
            result.setProcessingTimeMs(System.currentTimeMillis() - start);
            log.info("[Phase 3] 완료 - {}건, {}ms", success, result.getProcessingTimeMs());
            return result;

        } catch (IOException e) {
            throw new RuntimeException("엑셀 파일 처리 오류", e);
        }
    }

    private Course parseRow(Row row) {
        Course course = new Course();
        course.setTitle(getCellValue(row.getCell(0)));
        course.setDescription(getCellValue(row.getCell(1)));
        course.setCategory(getCellValue(row.getCell(2)));
        course.setInstructor(getCellValue(row.getCell(3)));
        course.setDifficulty(getCellValue(row.getCell(4)));
        course.setDuration(getCellValue(row.getCell(5)));
        String thumbnail = getCellValue(row.getCell(6));
        course.setThumbnail(thumbnail.isEmpty() ? "/default-thumbnail.jpg" : thumbnail);
        return course;
    }

    private String getCellValue(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((int) cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }
}
