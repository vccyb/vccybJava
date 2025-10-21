package com.example.vccyb.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class FileService {

    // 没加buffer
    // https://github.com/benbalter/gman/archive/refs/heads/master.zip . 377KB 2.5S
    // https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.82/bin/apache-tomcat-9.0.82.zip 11.7Mb 141S

    // 加了buffer
    // https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.82/bin/apache-tomcat-9.0.82.zip 11.7Mb 59S


    @Value("${file.download.path}")
    private String basePath;

    @Async
    public void downloadAndSave(String fileUrl, String version) {
        System.out.println("Downloading file from: " + fileUrl);
        System.out.println("Saving file to: " + version);
        System.out.println("basePath: " + basePath);

        long startTime = System.currentTimeMillis();

        try {
            // 创建目录
            Path targetDir = Paths.get(basePath, version);
            if (!Files.exists(targetDir)) {
                Files.createDirectories(targetDir);
                System.out.println("目录已创建: " + targetDir);
            } else {
                System.out.println("目录已存在: " + targetDir);
            }

            // 获取文件名并构造目标路径
            String fileName = getFileNameFromUrl(fileUrl);
            Path targetPath = targetDir.resolve(fileName);

            // 检查文件是否已存在
            if (Files.exists(targetPath)) {
                long fileSize = Files.size(targetPath);
                System.out.println("文件已存在，跳过下载: " + targetPath.toString());
                System.out.println("文件大小: " + fileSize + " 字节 (" + formatFileSize(fileSize) + ")");
                return;
            }

            // 下载文件
            URL url = new URL(fileUrl);
            try (InputStream inputStream = url.openStream();
                 FileOutputStream fos = new FileOutputStream(targetPath.toFile())) {
                // 缓存
                int bufferSize = 1024 * 1024;
                byte[] buffer = new byte[bufferSize];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    fos.write(buffer, 0, bytesRead);
                }
            }

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;


            // 获取下载后的文件大小
            long fileSize = Files.size(targetPath);
            System.out.println("文件下载成功: " + targetPath.toString());
            System.out.println("文件大小: " + fileSize + " 字节 (" + formatFileSize(fileSize) + ")");
            System.out.println("下载耗时: " + duration + " 毫秒 (" + (duration / 1000.0) + " 秒)");

        } catch (MalformedURLException e) {
            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;
            System.err.println("无效的URL: " + fileUrl);
            System.err.println("耗时: " + duration + " 毫秒");
            throw new RuntimeException(e);
        } catch (IOException e) {
            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;
            System.err.println("文件下载或IO操作失败: " + e.getMessage());
            System.err.println("耗时: " + duration + " 毫秒");
            throw new RuntimeException(e);
        }
    }

    private String getFileNameFromUrl(String fileUrl) {
        String fileName = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
        if (fileName.isEmpty()) {
            fileName = "downloaded_file.zip";
        }
        return fileName;
    }


    // 格式化文件大小显示
    private String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else if (size < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", size / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", size / (1024.0 * 1024 * 1024));
        }
    }
}