package com.sau.sphazard.modules.recognition.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.api.PageVO;
import com.sau.sphazard.infrastructure.oss.OssUrlResolver;
import com.sau.sphazard.modules.recognition.dto.MediaUploadDTO;
import com.sau.sphazard.modules.recognition.entity.RawMedia;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import com.sau.sphazard.modules.recognition.service.MediaService;
import com.sau.sphazard.modules.recognition.vo.MediaUploadVO;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/media")
public class MediaController {

    private final MediaService mediaService;
    private final RawMediaMapper rawMediaMapper;
    private final OssUrlResolver ossUrlResolver;

    public MediaController(MediaService mediaService, RawMediaMapper rawMediaMapper, OssUrlResolver ossUrlResolver) {
        this.mediaService = mediaService;
        this.rawMediaMapper = rawMediaMapper;
        this.ossUrlResolver = ossUrlResolver;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResult<MediaUploadVO> upload(@Valid MediaUploadDTO dto) {
        MultipartFile file = dto.getFile();
        return ApiResult.success(mediaService.upload(dto, file));
    }

    @GetMapping
    public ApiResult<List<MediaUploadVO>> list(@RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "50") Integer limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return ApiResult.success(rawMediaMapper.selectList(keyword, safeLimit).stream().map(this::toVO).toList());
    }

    @GetMapping("/page")
    public ApiResult<PageVO<MediaUploadVO>> page(@RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "1") Integer pageNum,
                                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        int safePageNum = safePageNum(pageNum);
        int safePageSize = safePageSize(pageSize);
        long total = rawMediaMapper.countList(keyword);
        List<MediaUploadVO> rows = rawMediaMapper.selectPage(keyword, offset(safePageNum, safePageSize), safePageSize)
                .stream()
                .map(this::toVO)
                .toList();
        return ApiResult.success(PageVO.of(total, rows));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        rawMediaMapper.deleteById(id);
        return ApiResult.success();
    }

    private MediaUploadVO toVO(RawMedia entity) {
        MediaUploadVO vo = new MediaUploadVO();
        vo.setId(entity.getId());
        vo.setMediaNo(entity.getMediaNo());
        vo.setSourceId(entity.getSourceId());
        vo.setSiteId(entity.getSiteId());
        vo.setDeviceCode(entity.getDeviceCode());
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

    private int safePageNum(Integer pageNum) {
        return Math.max(1, pageNum == null ? 1 : pageNum);
    }

    private int safePageSize(Integer pageSize) {
        return Math.max(1, Math.min(pageSize == null ? 10 : pageSize, 100));
    }

    private int offset(int pageNum, int pageSize) {
        return (pageNum - 1) * pageSize;
    }
}
