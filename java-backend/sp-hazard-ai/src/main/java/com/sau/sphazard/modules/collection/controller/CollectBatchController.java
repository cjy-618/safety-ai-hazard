package com.sau.sphazard.modules.collection.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.api.PageVO;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.security.AuthContext;
import com.sau.sphazard.modules.collection.dto.CollectBatchCreateDTO;
import com.sau.sphazard.modules.collection.dto.CollectBatchStatusDTO;
import com.sau.sphazard.modules.collection.entity.CollectBatch;
import com.sau.sphazard.modules.collection.mapper.CollectBatchMapper;
import com.sau.sphazard.modules.collection.vo.CollectBatchVO;
import jakarta.validation.Valid;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/collection/batches")
public class CollectBatchController {

    private static final Set<String> SUPPORT_STATUS = Set.of("INIT", "COLLECTING", "CLEANING", "ANNOTATING", "DONE");
    private static final DateTimeFormatter BATCH_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final CollectBatchMapper collectBatchMapper;

    public CollectBatchController(CollectBatchMapper collectBatchMapper) {
        this.collectBatchMapper = collectBatchMapper;
    }

    @GetMapping
    public ApiResult<List<CollectBatchVO>> list(@RequestParam(required = false) String keyword) {
        return ApiResult.success(collectBatchMapper.selectList(keyword));
    }

    @GetMapping("/page")
    public ApiResult<PageVO<CollectBatchVO>> page(@RequestParam(required = false) String keyword,
                                                  @RequestParam(defaultValue = "1") Integer pageNum,
                                                  @RequestParam(defaultValue = "10") Integer pageSize) {
        int safePageNum = safePageNum(pageNum);
        int safePageSize = safePageSize(pageSize);
        long total = collectBatchMapper.countList(keyword);
        List<CollectBatchVO> rows = collectBatchMapper.selectPage(keyword, offset(safePageNum, safePageSize), safePageSize);
        return ApiResult.success(PageVO.of(total, rows));
    }

    @PostMapping
    public ApiResult<CollectBatchVO> create(@Valid @RequestBody CollectBatchCreateDTO dto) {
        CollectBatch entity = new CollectBatch();
        entity.setBatchNo(StringUtils.hasText(dto.getBatchNo()) ? dto.getBatchNo() : generateBatchNo());
        entity.setBatchName(StringUtils.hasText(dto.getBatchName()) ? dto.getBatchName() : "默认采集批次");
        entity.setSourceId(dto.getSourceId() == null ? 0L : dto.getSourceId());
        entity.setOrgUnitId(0L);
        entity.setSiteId(dto.getSiteId());
        entity.setCollectDate(LocalDate.now());
        entity.setCollector(StringUtils.hasText(dto.getCollector()) ? dto.getCollector() : AuthContext.currentUsername("system"));
        entity.setStatus("INIT");
        entity.setTotalCount(0);
        entity.setValidCount(0);
        entity.setInvalidCount(0);
        entity.setDuplicateCount(0);
        entity.setRemark(dto.getRemark());
        collectBatchMapper.insert(entity);
        return ApiResult.success(collectBatchMapper.selectList(entity.getBatchNo()).stream().findFirst().orElse(null));
    }

    @PatchMapping("/{id}/status")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody CollectBatchStatusDTO dto) {
        if (!SUPPORT_STATUS.contains(dto.getStatus())) {
            throw new BusinessException("采集批次状态不支持");
        }
        collectBatchMapper.updateStatus(id, dto.getStatus());
        return ApiResult.success();
    }

    private String generateBatchNo() {
        return "BATCH-" + LocalDate.now().format(BATCH_FORMATTER) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
