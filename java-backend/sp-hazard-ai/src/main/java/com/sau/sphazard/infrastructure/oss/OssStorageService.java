package com.sau.sphazard.infrastructure.oss;

import org.springframework.web.multipart.MultipartFile;

public interface OssStorageService {

    OssUploadResult uploadRawImage(MultipartFile file, String objectName, String batchNo);

    void deleteObject(String objectKey);
}
