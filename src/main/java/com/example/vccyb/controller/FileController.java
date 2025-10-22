package com.example.vccyb.controller;

import com.example.vccyb.model.UploadFileRequest;
import com.example.vccyb.model.DownloadTask;
import com.example.vccyb.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RequiredArgsConstructor
@RestController
@RequestMapping("/file")
public class FileController {

    private final FileService fileService;

    @PostMapping("/upload")
    public String upload() {
        return "上传成功";
    }

    @PostMapping("/uploadByUrl")
    public ResponseEntity<?> uploadByUrl(@RequestBody UploadFileRequest request) {
        try {
            // 在Controller中生成任务ID
            String taskId = generateTaskId(request.getVersion());
            
            // 添加任务到Service
            fileService.addTask(taskId, request.getFileUrl());
            
            // 异步执行下载
            fileService.downloadAndSaveAsync(request.getFileUrl(), request.getVersion(), taskId);
            
            return ResponseEntity.ok(Map.of(
                "taskId", taskId,
                "message", "文件下载已启动，下载完成后将自动执行后续任务"
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                "error", "启动下载失败: " + e.getMessage()
            ));
        }
    }
    
    @GetMapping("/download/status/{taskId}")
    public ResponseEntity<?> getDownloadStatus(@PathVariable String taskId) {
        try {
            DownloadTask task = fileService.getDownloadTask(taskId);
            if (task == null) {
                return ResponseEntity.status(404).body(Map.of(
                    "error", "下载任务不存在"
                ));
            }
            
            return ResponseEntity.ok(task);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                "error", "查询任务状态失败: " + e.getMessage()
            ));
        }
    }
    
    private String generateTaskId(String version) {
        String timestamp = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return "task_" + version + "_" + timestamp;
    }
}