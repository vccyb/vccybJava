package com.example.vccyb.controller;

import com.example.vccyb.Model.UploadFileRequest;
import com.example.vccyb.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
    public ResponseEntity<String> uploadByUrl(
            @RequestBody UploadFileRequest request
    ) {

        try {
            fileService.downloadAndSave(request.getFileUrl(), request.getVersion());
            return ResponseEntity.ok("File downloaded successfully to version: ");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Download failed: " + e.getMessage());
        }
    }

}
