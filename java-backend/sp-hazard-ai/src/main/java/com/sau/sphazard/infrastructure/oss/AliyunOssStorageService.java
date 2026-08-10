package com.sau.sphazard.infrastructure.oss;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.sau.sphazard.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service
public class AliyunOssStorageService implements OssStorageService {

    private static final String ACCESS_KEY_ID_ENV = "ALIBABA_CLOUD_ACCESS_KEY_ID";
    private static final String ACCESS_KEY_SECRET_ENV = "ALIBABA_CLOUD_ACCESS_KEY_SECRET";
    private static final DateTimeFormatter YYYY_MM_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    private final OssProperties ossProperties;

    public AliyunOssStorageService(OssProperties ossProperties) {
        this.ossProperties = ossProperties;
    }

    @Override
    public OssUploadResult uploadRawImage(MultipartFile file, String objectName, String batchNo) {
        checkConfig();
        String objectKey = buildRawObjectKey(objectName, batchNo);
        OSS ossClient = createClient();
        try (InputStream inputStream = file.getInputStream()) {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            if (StringUtils.hasText(file.getContentType())) {
                metadata.setContentType(file.getContentType());
            }
            metadata.setContentDisposition("inline");
            ossClient.putObject(ossProperties.getBucketName(), objectKey, inputStream, metadata);
            return new OssUploadResult(objectKey, buildFileUrl(objectKey));
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException("素材上传失败");
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public void deleteObject(String objectKey) {
        if (!StringUtils.hasText(objectKey)) {
            return;
        }
        checkConfig();
        OSS ossClient = createClient();
        try {
            ossClient.deleteObject(ossProperties.getBucketName(), objectKey);
        } finally {
            ossClient.shutdown();
        }
    }

    private OSS createClient() {
        return new OSSClientBuilder().build(
                ossProperties.getEndpoint(),
                System.getenv(ACCESS_KEY_ID_ENV),
                System.getenv(ACCESS_KEY_SECRET_ENV));
    }

    private void checkConfig() {
        if (!StringUtils.hasText(ossProperties.getEndpoint())
                || !StringUtils.hasText(ossProperties.getBucketName())
                || !StringUtils.hasText(System.getenv(ACCESS_KEY_ID_ENV))
                || !StringUtils.hasText(System.getenv(ACCESS_KEY_SECRET_ENV))) {
            throw new BusinessException("素材上传失败");
        }
    }

    private String buildRawObjectKey(String objectName, String batchNo) {
        String yyyyMM = LocalDate.now().format(YYYY_MM_FORMATTER);
        String normalizedBatchNo = StringUtils.hasText(batchNo) ? batchNo : ossProperties.getDefaultBatchNo();
        return joinPath(ossProperties.getRootDir(), ossProperties.getRawDir(), yyyyMM, normalizedBatchNo, objectName);
    }

    private String buildFileUrl(String objectKey) {
        if (StringUtils.hasText(ossProperties.getPublicDomain())) {
            return trimRightSlash(ossProperties.getPublicDomain()) + "/" + objectKey;
        }
        String endpoint = trimEndpointProtocol(ossProperties.getEndpoint());
        return "https://" + ossProperties.getBucketName() + "." + endpoint + "/" + objectKey;
    }

    private String joinPath(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append('/');
            }
            builder.append(trimSlash(part));
        }
        return builder.toString();
    }

    private String trimSlash(String value) {
        String result = value;
        while (result.startsWith("/")) {
            result = result.substring(1);
        }
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private String trimRightSlash(String value) {
        String result = value;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private String trimEndpointProtocol(String endpoint) {
        if (endpoint.startsWith("https://")) {
            return endpoint.substring("https://".length());
        }
        if (endpoint.startsWith("http://")) {
            return endpoint.substring("http://".length());
        }
        return endpoint;
    }
}
