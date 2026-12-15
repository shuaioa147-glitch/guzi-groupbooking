package com.guzi.service;

import com.guzi.common.constant.MessageConstant;
import com.guzi.common.exception.BusinessException;
import com.guzi.config.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * MinIO 私有对象存储上传服务
 * 作用：把谷子实拍图、角色柄图上传到 MinIO，并返回一个可直接访问的 HTTP 图片 URL。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }

        String bucket = minioProperties.getBucketName();
        try {
            // 1. 首次上传时若存储桶不存在，自动创建并开启“公开只读”策略，让浏览器可以直接显示图片
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                String publicReadPolicy = """
                        {
                          "Version": "2012-10-17",
                          "Statement": [{
                            "Effect": "Allow",
                            "Principal": {"AWS": ["*"]},
                            "Action": ["s3:GetObject"],
                            "Resource": ["arn:aws:s3:::%s/*"]
                          }]
                        }
                        """.formatted(bucket);
                minioClient.setBucketPolicy(SetBucketPolicyArgs.builder()
                        .bucket(bucket)
                        .config(publicReadPolicy)
                        .build());
            }

            // 2. 用“日期目录 + UUID”重命名文件，彻底避免不同人上传同名文件（如 1.png）互相覆盖
            String originalName = file.getOriginalFilename();
            String ext = (originalName != null && originalName.contains("."))
                    ? originalName.substring(originalName.lastIndexOf("."))
                    : ".png";
            String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String objectName = dateDir + "/" + UUID.randomUUID().toString().replace("-", "") + ext;

            // 3. 流式上传到 MinIO
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(file.getInputStream(), file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());

            // 4. 拼接图片可访问 URL 返回给前端存库
            return minioProperties.getEndpoint() + "/" + bucket + "/" + objectName;
        } catch (Exception ex) {
            log.error("MinIO 上传图片失败: ", ex);
            throw new BusinessException(MessageConstant.FILE_UPLOAD_FAILED);
        }
    }
}
