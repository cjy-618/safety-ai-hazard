package com.sau.sphazard.modules.recognition.service.impl;

import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.infrastructure.oss.OssProperties;
import com.sau.sphazard.infrastructure.oss.OssStorageService;
import com.sau.sphazard.infrastructure.oss.OssUploadResult;
import com.sau.sphazard.infrastructure.oss.OssUrlResolver;
import com.sau.sphazard.modules.collection.mapper.CollectBatchMapper;
import com.sau.sphazard.modules.dict.mapper.DataSourceMapper;
import com.sau.sphazard.modules.platform.mapper.OrgUnitMapper;
import com.sau.sphazard.modules.platform.mapper.SiteMapper;
import com.sau.sphazard.modules.recognition.dto.MediaUploadDTO;
import com.sau.sphazard.modules.recognition.entity.RawMedia;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import com.sau.sphazard.modules.recognition.service.MediaService;
import com.sau.sphazard.modules.recognition.vo.MediaUploadVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class MediaServiceImpl implements MediaService {

    private static final Set<String> SUPPORTED_SUFFIXES = Set.of("jpg", "jpeg", "png", "bmp", "gif");
    private static final DateTimeFormatter MEDIA_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final RawMediaMapper rawMediaMapper;
    private final CollectBatchMapper collectBatchMapper;
    private final DataSourceMapper dataSourceMapper;
    private final OrgUnitMapper orgUnitMapper;
    private final SiteMapper siteMapper;
    private final OssStorageService ossStorageService;
    private final OssProperties ossProperties;
    private final OssUrlResolver ossUrlResolver;

    public MediaServiceImpl(RawMediaMapper rawMediaMapper,
                            CollectBatchMapper collectBatchMapper,
                            DataSourceMapper dataSourceMapper,
                            OrgUnitMapper orgUnitMapper,
                            SiteMapper siteMapper,
                            OssStorageService ossStorageService,
                            OssProperties ossProperties,
                            OssUrlResolver ossUrlResolver) {
        this.rawMediaMapper = rawMediaMapper;
        this.collectBatchMapper = collectBatchMapper;
        this.dataSourceMapper = dataSourceMapper;
        this.orgUnitMapper = orgUnitMapper;
        this.siteMapper = siteMapper;
        this.ossStorageService = ossStorageService;
        this.ossProperties = ossProperties;
        this.ossUrlResolver = ossUrlResolver;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MediaUploadVO upload(MediaUploadDTO dto, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }

        String originalFilename = StringUtils.cleanPath(String.valueOf(file.getOriginalFilename()));
        String suffix = getSuffix(originalFilename);
        if (!SUPPORTED_SUFFIXES.contains(suffix)) {
            throw new BusinessException("文件格式不支持");
        }

        String fileHash = calculateSha256(file);
        if (rawMediaMapper.selectByFileHash(fileHash) != null) {
            throw new BusinessException("素材文件已存在");
        }

        validateReference(dto);

        ImageMeta imageMeta = readImageMeta(file);
        String storedFilename = UUID.randomUUID().toString().replace("-", "") + "." + suffix;
        OssUploadResult ossUploadResult = null;

        try {
            ossUploadResult = ossStorageService.uploadRawImage(file, storedFilename, ossProperties.getDefaultBatchNo());
            RawMedia entity = buildRawMedia(dto, originalFilename, suffix, fileHash, imageMeta, ossUploadResult.fileUrl());
            rawMediaMapper.insert(entity);
            if (dto.getBatchId() != null) {
                collectBatchMapper.incrementCount(dto.getBatchId(), 1);
            }
            return buildMediaUploadVO(entity);
        } catch (RuntimeException ex) {
            if (ossUploadResult != null) {
                deleteOssObjectQuietly(ossUploadResult.objectKey());
            }
            if (ex instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException("素材上传失败");
        }
    }

    private void validateReference(MediaUploadDTO dto) {
        if (dto.getBatchId() != null && collectBatchMapper.selectById(dto.getBatchId()) == null) {
            throw new BusinessException("采集批次不存在");
        }
        if (dto.getSourceId() != null && dataSourceMapper.selectById(dto.getSourceId()) == null) {
            throw new BusinessException("数据来源不存在");
        }
        if (dto.getOrgUnitId() != null && orgUnitMapper.selectById(dto.getOrgUnitId()) == null) {
            throw new BusinessException("组织不存在");
        }
        if (dto.getSiteId() != null && siteMapper.selectById(dto.getSiteId()) == null) {
            throw new BusinessException("场所不存在");
        }
    }

    private RawMedia buildRawMedia(MediaUploadDTO dto,
                                   String originalFilename,
                                   String suffix,
                                   String fileHash,
                                   ImageMeta imageMeta,
                                   String fileUrl) {
        RawMedia entity = new RawMedia();
        entity.setMediaNo(generateMediaNo());
        entity.setBatchId(defaultZero(dto.getBatchId()));
        entity.setSourceId(defaultZero(dto.getSourceId()));
        entity.setOrgUnitId(defaultZero(dto.getOrgUnitId()));
        entity.setSiteId(dto.getSiteId());
        entity.setFileName(originalFilename);
        entity.setFileUrl(fileUrl);
        entity.setThumbUrl(null);
        entity.setFileType("IMAGE");
        entity.setFileSuffix(suffix);
        entity.setFileSize(imageMeta.fileSize());
        entity.setFileHash(fileHash);
        entity.setWidth(imageMeta.width());
        entity.setHeight(imageMeta.height());
        entity.setCollectTime(LocalDateTime.now());
        entity.setDeviceCode(dto.getDeviceCode());
        entity.setQualityStatus("PENDING");
        entity.setCleanStatus("UNCHECKED");
        entity.setSensitiveFlag(0);
        return entity;
    }

    private MediaUploadVO buildMediaUploadVO(RawMedia entity) {
        MediaUploadVO vo = new MediaUploadVO();
        vo.setId(entity.getId());
        vo.setMediaNo(entity.getMediaNo());
        vo.setFileName(entity.getFileName());
        vo.setFileUrl(ossUrlResolver.resolve(entity.getFileUrl()));
        vo.setThumbUrl(entity.getThumbUrl());
        vo.setFileType(entity.getFileType());
        vo.setFileSuffix(entity.getFileSuffix());
        vo.setFileSize(entity.getFileSize());
        vo.setWidth(entity.getWidth());
        vo.setHeight(entity.getHeight());
        vo.setQualityStatus(entity.getQualityStatus());
        vo.setCleanStatus(entity.getCleanStatus());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }

    private String getSuffix(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    private ImageMeta readImageMeta(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            BufferedImage image = ImageIO.read(inputStream);
            if (image == null) {
                throw new BusinessException("文件格式不支持");
            }
            return new ImageMeta(image.getWidth(), image.getHeight(), file.getSize());
        } catch (IOException ex) {
            throw new BusinessException("素材上传失败");
        }
    }

    private String calculateSha256(MultipartFile file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream inputStream = file.getInputStream();
                 DigestInputStream digestInputStream = new DigestInputStream(inputStream, digest)) {
                byte[] buffer = new byte[8192];
                while (digestInputStream.read(buffer) != -1) {
                    // 读取流以完成摘要计算
                }
            }
            return bytesToHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new BusinessException("素材上传失败");
        }
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(String.format("%02x", value));
        }
        return builder.toString();
    }

    private String generateMediaNo() {
        return "MEDIA-" + LocalDateTime.now().format(MEDIA_NO_FORMATTER) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private Long defaultZero(Long value) {
        return value == null ? 0L : value;
    }

    private void deleteOssObjectQuietly(String objectKey) {
        try {
            ossStorageService.deleteObject(objectKey);
        } catch (RuntimeException ignored) {
        }
    }

    private record ImageMeta(Integer width, Integer height, Long fileSize) {
    }
}
