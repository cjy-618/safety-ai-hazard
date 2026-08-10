package com.sau.sphazard.modules.dataset.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.api.PageVO;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.security.AuthContext;
import com.sau.sphazard.infrastructure.oss.OssUrlResolver;
import com.sau.sphazard.modules.dataset.dto.DatasetItemCreateDTO;
import com.sau.sphazard.modules.dataset.dto.DatasetVersionStatusDTO;
import com.sau.sphazard.modules.dataset.entity.Dataset;
import com.sau.sphazard.modules.dataset.entity.DatasetVersion;
import com.sau.sphazard.modules.dataset.mapper.DatasetItemMapper;
import com.sau.sphazard.modules.dataset.mapper.DatasetMapper;
import com.sau.sphazard.modules.dataset.mapper.DatasetVersionMapper;
import com.sau.sphazard.modules.dataset.vo.DatasetItemVO;
import com.sau.sphazard.modules.dataset.vo.DatasetVersionVO;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetMapper datasetMapper;
    private final DatasetVersionMapper datasetVersionMapper;
    private final DatasetItemMapper datasetItemMapper;
    private final RawMediaMapper rawMediaMapper;
    private final OssUrlResolver ossUrlResolver;

    public DatasetController(DatasetMapper datasetMapper,
                             DatasetVersionMapper datasetVersionMapper,
                             DatasetItemMapper datasetItemMapper,
                             RawMediaMapper rawMediaMapper,
                             OssUrlResolver ossUrlResolver) {
        this.datasetMapper = datasetMapper;
        this.datasetVersionMapper = datasetVersionMapper;
        this.datasetItemMapper = datasetItemMapper;
        this.rawMediaMapper = rawMediaMapper;
        this.ossUrlResolver = ossUrlResolver;
    }

    @GetMapping("/versions")
    public ApiResult<List<DatasetVersionVO>> versions() {
        ensureDefaultDataset();
        List<DatasetVersionVO> versions = datasetVersionMapper.selectList();
        for (int i = 0; i < versions.size(); i++) {
            DatasetVersionVO version = versions.get(i);
            version.setCurrentVersion(i == 0);
            version.setStatusText(resolveStatusText(version));
        }
        return ApiResult.success(versions);
    }

    @PostMapping("/versions")
    public ApiResult<Void> createVersion() {
        Dataset dataset = ensureDefaultDataset();
        int total = datasetItemMapper.countActive();
        int trainCount = (int) Math.round(total * 0.8);
        int valCount = (int) Math.round(total * 0.1);
        DatasetVersion entity = new DatasetVersion();
        int next = datasetVersionMapper.countAll() + 1;
        entity.setDatasetId(dataset.getId());
        entity.setVersionCode("V1.0." + next);
        entity.setVersionName("数据集版本 " + next);
        entity.setSampleCount(total);
        entity.setTrainCount(trainCount);
        entity.setValCount(valCount);
        entity.setTestCount(total - trainCount - valCount);
        entity.setBuildStrategy("MANUAL");
        entity.setFrozenFlag(0);
        entity.setDescription("DRAFT");
        entity.setCreatedBy(AuthContext.currentUsername("system"));
        datasetVersionMapper.insert(entity);
        return ApiResult.success();
    }

    @PatchMapping("/versions/{id}/status")
    public ApiResult<Void> updateVersionStatus(@PathVariable Long id, @Valid @RequestBody DatasetVersionStatusDTO dto) {
        String status = dto.getStatus().toUpperCase(Locale.ROOT);
        if ("PUBLISHED".equals(status)) {
            datasetVersionMapper.updateStatus(id, 1, "PUBLISHED");
        } else if ("ARCHIVED".equals(status)) {
            datasetVersionMapper.updateStatus(id, 1, "ARCHIVED");
        } else {
            datasetVersionMapper.updateStatus(id, 0, "DRAFT");
        }
        return ApiResult.success();
    }

    @GetMapping("/items")
    public ApiResult<List<DatasetItemVO>> items(@RequestParam(required = false) String keyword) {
        List<DatasetItemVO> items = datasetItemMapper.selectList(keyword);
        items.forEach(item -> item.setFileUrl(ossUrlResolver.resolve(item.getFileUrl())));
        return ApiResult.success(items);
    }

    @GetMapping("/items/page")
    public ApiResult<PageVO<DatasetItemVO>> itemPage(@RequestParam(required = false) String keyword,
                                                     @RequestParam(defaultValue = "1") Integer pageNum,
                                                     @RequestParam(defaultValue = "10") Integer pageSize) {
        int safePageNum = safePageNum(pageNum);
        int safePageSize = safePageSize(pageSize);
        long total = datasetItemMapper.countList(keyword);
        List<DatasetItemVO> rows = datasetItemMapper.selectPage(keyword, offset(safePageNum, safePageSize), safePageSize);
        rows.forEach(item -> item.setFileUrl(ossUrlResolver.resolve(item.getFileUrl())));
        return ApiResult.success(PageVO.of(total, rows));
    }

    @PostMapping("/items")
    public ApiResult<Void> addItem(@Valid @RequestBody DatasetItemCreateDTO dto) {
        if (rawMediaMapper.selectById(dto.getMediaId()) == null) {
            throw new BusinessException("素材不存在");
        }
        if (datasetItemMapper.selectActiveIdByMediaId(dto.getMediaId()) == null) {
            datasetItemMapper.insert(dto.getMediaId(), "页面加入数据集");
        }
        return ApiResult.success();
    }

    @DeleteMapping("/items/{id}")
    public ApiResult<Void> removeItem(@PathVariable Long id) {
        datasetItemMapper.removeById(id);
        return ApiResult.success();
    }

    private Dataset ensureDefaultDataset() {
        Dataset dataset = datasetMapper.selectDefault();
        if (dataset != null) {
            return dataset;
        }
        Dataset entity = new Dataset();
        entity.setDatasetCode("DEFAULT_DATASET");
        entity.setDatasetName("默认隐患识别数据集");
        entity.setDatasetType("TRAINING");
        entity.setStatus("ACTIVE");
        entity.setDescription("前端页面默认数据集");
        entity.setCreatedBy(AuthContext.currentUsername("system"));
        entity.setUpdatedBy(AuthContext.currentUsername("system"));
        datasetMapper.insert(entity);
        return entity;
    }

    private String resolveStatusText(DatasetVersionVO version) {
        if ("ARCHIVED".equalsIgnoreCase(version.getDescription())) {
            return "已归档";
        }
        if (version.getFrozenFlag() != null && version.getFrozenFlag() == 1) {
            return "已发布";
        }
        return "草稿";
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
