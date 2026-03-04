package com.example.excelbulkupload.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ImportResult {
    private int totalRows;
    private int successCount;
    private int failureCount;
    private long processingTimeMs;
    private List<String> errors = new ArrayList<>();
    private LocalDateTime startTime = LocalDateTime.now();
    private LocalDateTime endTime;

    public void complete() { this.endTime = LocalDateTime.now(); }
    public void addError(int row, String msg) { errors.add("Row " + row + ": " + msg); }

    // Getters & Setters
    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }
    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }
    public int getFailureCount() { return failureCount; }
    public void setFailureCount(int failureCount) { this.failureCount = failureCount; }
    public long getProcessingTimeMs() { return processingTimeMs; }
    public void setProcessingTimeMs(long processingTimeMs) { this.processingTimeMs = processingTimeMs; }
    public List<String> getErrors() { return errors; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
}
