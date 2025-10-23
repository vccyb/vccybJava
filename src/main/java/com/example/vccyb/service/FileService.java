package com.example.vccyb.service;

import com.example.vccyb.model.DownloadTask;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

@Slf4j
@Service
public class FileService {

    @Value("${file.download.path}")
    private String basePath;
    
    // 存储下载任务状态
    private final Map<String, DownloadTask> downloadTasks = new ConcurrentHashMap<>();
    
    // 可自定义的持久化函数，默认为日志打印
    private Consumer<DownloadTask> persistTaskFunction = task -> {
        log.info("模拟持久化任务状态到数据库: taskId={}, status={}, retryCount={}", 
            task.getId(), task.getStatus(), task.getRetryCount());
    };

    public void addTask(String taskId, String fileUrl) {
        DownloadTask task = new DownloadTask(taskId, fileUrl);
        downloadTasks.put(taskId, task);
    }
    
    public DownloadTask getDownloadTask(String taskId) {
        return downloadTasks.get(taskId);
    }

    
    /**
     * 持久化任务状态
     * @param task 任务对象
     */
    private void persistTask(DownloadTask task) {
        try {
            persistTaskFunction.accept(task);
        } catch (Exception e) {
            log.error("持久化任务状态失败: taskId={}, error={}", task.getId(), e.getMessage());
        }
    }

    @Async
    @Retryable(
            retryFor = {IOException.class},
            noRetryFor = {MalformedURLException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public void downloadAndSaveAsync(String fileUrl, String version, String taskId) throws IOException {
        DownloadTask task = downloadTasks.get(taskId);
        
        // 更新重试计数
        int currentRetry = task.getRetryCount();
        task.setRetryCount(currentRetry + 1);
        
        log.info("开始异步下载文件: {} (第{}次尝试)", fileUrl, currentRetry + 1);
        log.info("保存到版本目录: {}", version);
        log.info("基础路径: {}", basePath);
        
        // 只在第一次尝试时持久化初始状态
        if (currentRetry == 0) {
            persistTask(task);
        }

        try {
            // 执行下载逻辑
            executeDownloadLogic(fileUrl, version, task, currentRetry);
        } catch (MalformedURLException e) {
            handleTaskFailure(task, "无效的URL: " + e.getMessage(), e);
            throw e;
        } catch (IOException e) {
            handleTaskFailure(task, "文件下载或IO操作失败: " + e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 执行下载逻辑
     */
    private void executeDownloadLogic(String fileUrl, String version, DownloadTask task, int currentRetry) throws IOException {
        // 创建目录
        Path targetDir = createTargetDirectory(version);
        
        // 获取文件名并构造目标路径
        String fileName = getFileNameFromUrl(fileUrl);
        Path targetPath = targetDir.resolve(fileName);

        // 检查文件是否已存在，如果存在且是重试，则删除文件以确保重新下载
        handleExistingFile(targetPath, currentRetry);
        
        // 检查文件是否已存在（非重试情况）
        if (Files.exists(targetPath)) {
            handleExistingFileSkip(fileUrl, targetPath, task);
            return;
        }

        // 下载文件
        downloadFile(fileUrl, targetPath, currentRetry);

        // 处理下载成功
        handleDownloadSuccess(targetPath, task);
    }
    
    /**
     * 创建目标目录
     */
    private Path createTargetDirectory(String version) throws IOException {
        Path targetDir = Paths.get(basePath, version);
        if (!Files.exists(targetDir)) {
            Files.createDirectories(targetDir);
            log.info("目录已创建: {}", targetDir);
        } else {
            log.info("目录已存在: {}", targetDir);
        }
        return targetDir;
    }
    
    /**
     * 处理已存在的文件
     */
    private void handleExistingFile(Path targetPath, int currentRetry) throws IOException {
        if (Files.exists(targetPath) && currentRetry > 0) {
            log.info("检测到重试且文件已存在，删除文件以重新下载: {}", targetPath.toString());
            Files.delete(targetPath);
        }
    }
    
    /**
     * 处理跳过已存在文件的情况
     */
    private void handleExistingFileSkip(String fileUrl, Path targetPath, DownloadTask task) throws IOException {
        long fileSize = Files.size(targetPath);
        log.info("文件已存在，跳过下载: {}", targetPath.toString());
        log.info("文件大小: {} 字节 ({})", fileSize, formatFileSize(fileSize));
        
        // 更新任务状态
        task.setStatus("SUCCESS");
        task.setEndTime(LocalDateTime.now());
        task.setSavedPath(targetPath.toString());
        // 清空之前的错误信息
        task.setErrorMessage(null);
        
        boolean uploadedToCmc = defaultPostDownloadTask(targetPath.toString());
        task.setUploadedToCmc(uploadedToCmc);
        
        // 持久化任务状态（成功时）
        persistTask(task);
    }
    
    /**
     * 下载文件
     */
    private void downloadFile(String fileUrl, Path targetPath, int currentRetry) throws IOException {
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

                // 模拟网络连接失败 - 添加在这里
                if (currentRetry < 2) {
                    throw new IOException("模拟网络连接失败");
                }
                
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
    }
    
    /**
     * 处理下载成功
     */
    private void handleDownloadSuccess(Path targetPath, DownloadTask task) throws IOException {
        // 获取下载后的文件大小
        long fileSize = Files.size(targetPath);
        log.info("文件下载成功: {}", targetPath.toString());
        log.info("文件大小: {} 字节 ({})", fileSize, formatFileSize(fileSize));
        
        // 更新任务状态
        task.setStatus("SUCCESS");
        task.setEndTime(LocalDateTime.now());
        task.setSavedPath(targetPath.toString());
        // 清空之前的错误信息
        task.setErrorMessage(null);
        
        // 执行下载完成后的任务
        boolean uploadedToCmc = defaultPostDownloadTask(targetPath.toString());
        task.setUploadedToCmc(uploadedToCmc);
        
        // 持久化任务状态（成功时）
        persistTask(task);
    }
    
    /**
     * 处理任务失败
     */
    private void handleTaskFailure(DownloadTask task, String errorMessage, Exception e) {
        log.error(errorMessage);
        
        if (e instanceof IOException && task.getRetryCount() >= 3) {
            log.error("文件下载或IO操作失败，已达到最大重试次数: {}", e.getMessage());
        } else if (e instanceof IOException) {
            log.warn("文件下载或IO操作失败，准备进行第{}次重试: {}", task.getRetryCount() + 1, e.getMessage());
        }
        
        // 更新任务状态
        task.setStatus("FAILED");
        task.setEndTime(LocalDateTime.now());
        task.setErrorMessage(errorMessage);
        
        // 持久化任务状态（失败时）
        persistTask(task);
    }

    /**
     * 默认的下载完成后任务
     * @param filePath 下载文件的路径
     * @return 是否成功上传到CMC
     */
    private boolean defaultPostDownloadTask(String filePath) {
        log.info("执行默认的下载完成任务，文件路径: {}", filePath);
        // 这里可以添加任何下载完成后的默认处理逻辑
        
        // 模拟上传到CMC的操作
        boolean uploadedToCmc = true; // 假设上传总是成功
        log.info("文件已上传到CMC: {}", uploadedToCmc);
        log.info("默认任务执行完毕");
        return uploadedToCmc;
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