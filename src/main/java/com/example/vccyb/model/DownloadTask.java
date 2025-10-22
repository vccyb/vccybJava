package com.example.vccyb.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DownloadTask {
    private String id;
    private String status; // DOWNLOADING, SUCCESS, FAILED
    private String fileUrl;
    private String savedPath;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String errorMessage;
    private boolean isUploadedToCmc;
    private int retryCount;
    
    public DownloadTask(String id, String fileUrl) {
        this.id = id;
        this.fileUrl = fileUrl;
        this.status = "DOWNLOADING";
        this.startTime = LocalDateTime.now();
    }
    
    public String getFormattedStartTime() {
        if (startTime == null) {
            return null;
        }
        return startTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
    
    public String getFormattedEndTime() {
        if (endTime == null) {
            return null;
        }
        return endTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}