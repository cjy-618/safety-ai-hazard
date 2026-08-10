package com.sau.sphazard.infrastructure.oss;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OssUrlResolver {

    private final OssProperties ossProperties;

    public OssUrlResolver(OssProperties ossProperties) {
        this.ossProperties = ossProperties;
    }

    public String resolve(String fileUrl) {
        if (!StringUtils.hasText(fileUrl) || !StringUtils.hasText(ossProperties.getPublicDomain())) {
            return fileUrl;
        }
        String publicDomain = trimRightSlash(ossProperties.getPublicDomain());
        if (fileUrl.startsWith(publicDomain + "/")) {
            return fileUrl;
        }
        String objectKey = extractObjectKey(fileUrl);
        if (!StringUtils.hasText(objectKey)) {
            return fileUrl;
        }
        return publicDomain + "/" + objectKey;
    }

    private String extractObjectKey(String fileUrl) {
        String rootDir = trimSlash(ossProperties.getRootDir());
        int rootIndex = fileUrl.indexOf(rootDir + "/");
        if (rootIndex < 0) {
            return null;
        }
        return fileUrl.substring(rootIndex);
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
}
