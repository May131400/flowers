package com.flower.shop.utils;

import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

public class FileUploadUtil {

    /**
     * 保存文件到指定目录
     * @param file 上传的文件
     * @param uploadDir 上传目录（绝对路径）
     * @return 返回相对路径（用于web访问）
     * @throws IOException
     */
    public static String saveFile(MultipartFile file, String uploadDir) throws IOException {
        if (file.isEmpty()) {
            throw new IOException("上传的文件为空");
        }

        // 创建上传目录
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // 验证文件类型
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new IOException("只支持图片文件上传");
        }

        // 生成唯一文件名
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) {
            throw new IOException("文件名不能为空");
        }

        String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String newFileName = java.util.UUID.randomUUID().toString() + fileExtension;

        // 保存文件
        Path targetPath = Paths.get(uploadDir, newFileName);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        return newFileName;
    }

    /**
     * 保存用户头像
     * @param file 头像文件
     * @param userId 用户ID
     * @return 返回相对路径
     * @throws IOException
     */
    public static String saveAvatar(MultipartFile file, Long userId) throws IOException {
        // 头像保存路径：uploads/avatars/
        String uploadDir = "uploads/avatars/";

        // 创建目录
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // 生成文件名：user_{userId}_{timestamp}.ext
        String originalFilename = file.getOriginalFilename();
        String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String newFileName = "user_" + userId + "_" + System.currentTimeMillis() + fileExtension;

        // 保存文件
        Path targetPath = Paths.get(uploadDir, newFileName);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        return "/" + uploadDir + newFileName;
    }

    /**
     * 删除文件
     * @param filePath 文件路径
     * @return 是否删除成功
     */
    public static boolean deleteFile(String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return false;
        }

        try {
            // 如果是以 "/" 开头，去掉它
            if (filePath.startsWith("/")) {
                filePath = filePath.substring(1);
            }

            Path path = Paths.get(filePath);
            return Files.deleteIfExists(path);
        } catch (IOException e) {
            System.err.println("删除文件失败: " + filePath + " - " + e.getMessage());
            return false;
        }
    }

    /**
     * 验证图片文件
     * @param file 上传的文件
     * @param maxSizeMB 最大文件大小（MB）
     * @return 验证是否通过
     */
    public static String validateImageFile(MultipartFile file, int maxSizeMB) {
        if (file.isEmpty()) {
            return "请选择文件";
        }

        // 检查文件类型
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            return "只支持图片文件（JPG、PNG等）";
        }

        // 检查文件扩展名
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) {
            return "文件名无效";
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf(".") + 1).toLowerCase();
        if (!extension.matches("jpg|jpeg|png|gif|bmp")) {
            return "不支持的文件格式，请上传 JPG、PNG、GIF 或 BMP 格式的图片";
        }

        // 检查文件大小
        long maxSize = maxSizeMB * 1024 * 1024; // 转换为字节
        if (file.getSize() > maxSize) {
            return "文件大小不能超过 " + maxSizeMB + "MB";
        }

        return null; // 验证通过
    }

    /**
     * 保存文件到指定目录（使用指定文件名）
     */
    public static String saveFile(MultipartFile file, String uploadDir, String filename) throws IOException {
        if (file.isEmpty()) {
            throw new IOException("上传的文件为空");
        }

        // 创建上传目录
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // 验证文件类型
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new IOException("只支持图片文件上传");
        }

        // 保存文件
        Path targetPath = Paths.get(uploadDir, filename);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        return filename;
    }

}