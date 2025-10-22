package com.example.vccyb.service;

import com.example.vccyb.model.DownloadTask;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class FileService {

    @Value("${file.download.path}")
    private String basePath;
    
    // 存储下载任务状态
    private final Map<String, DownloadTask> downloadTasks = new ConcurrentHashMap<>();

    public void addTask(String taskId, String fileUrl) {
        DownloadTask task = new DownloadTask(taskId, fileUrl);
        downloadTasks.put(taskId, task);
    }
    
    public DownloadTask getDownloadTask(String taskId) {
        return downloadTasks.get(taskId);
    }

    @Async
    public CompletableFuture<Void> downloadAndSaveAsync(String fileUrl, String version, String taskId) {
        DownloadTask task = downloadTasks.get(taskId);
        log.info("开始异步下载文件: {}", fileUrl);
        log.info("保存到版本目录: {}", version);
        log.info("基础路径: {}", basePath);

        try {
            // 创建目录
            Path targetDir = Paths.get(basePath, version);
            if (!Files.exists(targetDir)) {
                Files.createDirectories(targetDir);
                log.info("目录已创建: {}", targetDir);
            } else {
                log.info("目录已存在: {}", targetDir);
            }

            // 获取文件名并构造目标路径
            String fileName = getFileNameFromUrl(fileUrl);
            Path targetPath = targetDir.resolve(fileName);

            // 检查文件是否已存在
            if (Files.exists(targetPath)) {
                long fileSize = Files.size(targetPath);
                log.info("文件已存在，跳过下载: {}", targetPath.toString());
                log.info("文件大小: {} 字节 ({})", fileSize, formatFileSize(fileSize));
                
                // 更新任务状态
                task.setStatus("SUCCESS");
                task.setEndTime(LocalDateTime.now());
                task.setSavedPath(targetPath.toString());
                
                defaultPostDownloadTask(targetPath.toString());
                return CompletableFuture.completedFuture(null);
            }

            // 下载文件
            URL url = new URL(fileUrl);
            try (InputStream inputStream = url.openStream();
                 FileOutputStream fos = new FileOutputStream(targetPath.toFile())) {
                
                // 获取文件总大小
                long totalBytes = getContentLength(url);
                if (totalBytes > 0) {
                    log.info("文件总大小: {}", formatFileSize(totalBytes));
                } else {
                    log.warn("无法获取文件大小");
                }
                
                // 缓存
                int bufferSize = 1024 * 1024;
                byte[] buffer = new byte[bufferSize];
                int bytesRead;
                long totalBytesRead = 0;
                int lastProgress = 0;
                
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    fos.write(buffer, 0, bytesRead);
                    totalBytesRead += bytesRead;
                    
                    // 计算并打印下载进度
                    if (totalBytes > 0) {
                        int progress = (int) ((totalBytesRead * 100) / totalBytes);
                        if (progress >= lastProgress + 5) { // 每增加5%打印一次进度
                            lastProgress = progress;
                            log.info("下载进度: {}% ({}/{})", 
                                progress, 
                                formatFileSize(totalBytesRead), 
                                formatFileSize(totalBytes));
                        }
                    }
                }
            }

            // 获取下载后的文件大小
            long fileSize = Files.size(targetPath);
            log.info("文件下载成功: {}", targetPath.toString());
            log.info("文件大小: {} 字节 ({})", fileSize, formatFileSize(fileSize));
            
            // 更新任务状态
            task.setStatus("SUCCESS");
            task.setEndTime(LocalDateTime.now());
            task.setSavedPath(targetPath.toString());
            
            // 执行下载完成后的任务
            defaultPostDownloadTask(targetPath.toString());
            
            // 返回完成的CompletableFuture
            return CompletableFuture.completedFuture(null);

        } catch (MalformedURLException e) {
            log.error("无效的URL: {}", fileUrl);
            // 更新任务状态
            task.setStatus("FAILED");
            task.setEndTime(LocalDateTime.now());
            task.setErrorMessage("无效的URL: " + e.getMessage());
        } catch (IOException e) {
            log.error("文件下载或IO操作失败: {}", e.getMessage());
            // 更新任务状态
            task.setStatus("FAILED");
            task.setEndTime(LocalDateTime.now());
            task.setErrorMessage("文件下载或IO操作失败: " + e.getMessage());
        }
        
        return CompletableFuture.completedFuture(null);
    }

    /**
     * 默认的下载完成后任务
     * @param filePath 下载文件的路径
     */
    private void defaultPostDownloadTask(String filePath) {
        log.info("执行默认的下载完成任务，文件路径: {}", filePath);
        // 这里可以添加任何下载完成后的默认处理逻辑
        log.info("默认任务执行完毕");
    }

    private String getFileNameFromUrl(String fileUrl) {
        String fileName = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
        if (fileName.isEmpty()) {
            fileName = "downloaded_file.zip";
        }
        return fileName;
    }
    
    /**
     * 获取远程文件的大小
     */
    private long getContentLength(URL url) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD");
            connection.connect();
            
            long contentLength = connection.getContentLengthLong();
            return contentLength;
        } catch (Exception e) {
            log.warn("无法通过HEAD请求获取文件大小: {}", e.getMessage());
            return -1;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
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