package com.sau.sphazard.modules.review.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.api.PageVO;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.security.AuthContext;
import com.sau.sphazard.infrastructure.oss.OssUrlResolver;
import com.sau.sphazard.modules.recognition.entity.InferenceResult;
import com.sau.sphazard.modules.recognition.entity.InferenceTask;
import com.sau.sphazard.modules.recognition.mapper.InferenceResultMapper;
import com.sau.sphazard.modules.recognition.mapper.InferenceTaskMapper;
import com.sau.sphazard.modules.review.dto.ReviewClaimDTO;
import com.sau.sphazard.modules.review.dto.ReviewCreateDTO;
import com.sau.sphazard.modules.review.dto.ReviewDecisionDTO;
import com.sau.sphazard.modules.review.entity.ReviewRecord;
import com.sau.sphazard.modules.review.mapper.ReviewRecordMapper;
import com.sau.sphazard.modules.review.vo.ReviewTaskVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/review/records")
public class ReviewRecordController {

    private static final Set<String> SUPPORT_STATUS = Set.of(
            "PENDING", "PROCESSING", "CONFIRMED", "PASSED", "CORRECTED", "REJECTED"
    );
    private static final String DEFAULT_REVIEWER = "system";

    private final ReviewRecordMapper reviewRecordMapper;
    private final InferenceTaskMapper inferenceTaskMapper;
    private final InferenceResultMapper inferenceResultMapper;
    private final OssUrlResolver ossUrlResolver;

    public ReviewRecordController(ReviewRecordMapper reviewRecordMapper,
                                  InferenceTaskMapper inferenceTaskMapper,
                                  InferenceResultMapper inferenceResultMapper,
                                  OssUrlResolver ossUrlResolver) {
        this.reviewRecordMapper = reviewRecordMapper;
        this.inferenceTaskMapper = inferenceTaskMapper;
        this.inferenceResultMapper = inferenceResultMapper;
        this.ossUrlResolver = ossUrlResolver;
    }

    @GetMapping
    public ApiResult<List<ReviewTaskVO>> list(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) String status) {
        List<ReviewTaskVO> records = reviewRecordMapper.selectTaskList(keyword, status);
        records.forEach(this::resolveFileUrl);
        return ApiResult.success(records);
    }

    @GetMapping("/page")
    public ApiResult<PageVO<ReviewTaskVO>> page(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") Integer pageNum,
                                                @RequestParam(defaultValue = "10") Integer pageSize) {
        int safePageNum = safePageNum(pageNum);
        int safePageSize = safePageSize(pageSize);
        long total = reviewRecordMapper.countTaskList(keyword, status);
        List<ReviewTaskVO> records = reviewRecordMapper.selectTaskPage(keyword, status, offset(safePageNum, safePageSize), safePageSize);
        records.forEach(this::resolveFileUrl);
        return ApiResult.success(PageVO.of(total, records));
    }

    @GetMapping("/task/{taskId}")
    public ApiResult<ReviewTaskVO> detailByTaskId(@PathVariable Long taskId) {
        ReviewTaskVO record = reviewRecordMapper.selectTaskByTaskId(taskId);
        if (record != null) {
            resolveFileUrl(record);
        }
        return ApiResult.success(record);
    }

    @PostMapping
    public ApiResult<Void> create(@Valid @RequestBody ReviewCreateDTO dto) {
        InferenceTask task = inferenceTaskMapper.selectById(dto.getTaskId());
        if (task == null) {
            throw new BusinessException("识别任务不存在");
        }

        InferenceResult result = resolveResult(dto, task);
        Long resultId = result == null ? null : result.getId();
        ReviewRecord existing = reviewRecordMapper.selectByTaskAndResult(task.getId(), resultId);
        if (existing != null) {
            return ApiResult.success();
        }

        ReviewRecord entity = new ReviewRecord();
        entity.setTaskId(task.getId());
        entity.setInferenceResultId(resultId);
        entity.setFinalHazardTypeId(result == null ? null : result.getHazardTypeId());
        entity.setFinalLevelId(result == null ? null : result.getHazardLevelId());
        entity.setReviewStatus("PENDING");
        entity.setReviewStatusText(getReviewStatusText(entity.getReviewStatus()));
        entity.setReviewer(currentReviewer());
        entity.setReviewTime(LocalDateTime.now());
        reviewRecordMapper.insert(entity);
        return ApiResult.success();
    }

    @PatchMapping("/{id}/claim")
    public ApiResult<Void> claim(@PathVariable Long id, @RequestBody ReviewClaimDTO dto) {
        reviewRecordMapper.batchClaim(List.of(id), currentReviewer(), LocalDateTime.now());
        return ApiResult.success();
    }

    @PutMapping("/{id}/decision")
    public ApiResult<Void> decision(@PathVariable Long id, @Valid @RequestBody ReviewDecisionDTO dto) {
        if (!SUPPORT_STATUS.contains(dto.getReviewStatus())) {
            throw new BusinessException("复核状态不支持");
        }
        ReviewRecord entity = new ReviewRecord();
        entity.setId(id);
        entity.setReviewStatus(dto.getReviewStatus());
        entity.setReviewStatusText(getReviewStatusText(dto.getReviewStatus()));
        entity.setFinalHazardTypeId(dto.getFinalHazardTypeId());
        entity.setFinalLevelId(dto.getFinalLevelId());
        entity.setReviewComment(dto.getReviewComment());
        entity.setReviewer(currentReviewer());
        entity.setReviewTime(LocalDateTime.now());
        reviewRecordMapper.updateDecision(entity);
        return ApiResult.success();
    }

    private void resolveFileUrl(ReviewTaskVO record) {
        record.setFileUrl(ossUrlResolver.resolve(record.getFileUrl()));
    }

    private String currentReviewer() {
        return AuthContext.currentUsername(DEFAULT_REVIEWER);
    }

    private String getReviewStatusText(String status) {
        return switch (status) {
            case "PENDING" -> "待复核";
            case "PROCESSING" -> "复核中";
            case "CONFIRMED" -> "已确认";
            case "PASSED" -> "已通过";
            case "CORRECTED" -> "已修正";
            case "REJECTED" -> "已驳回";
            default -> status;
        };
    }

    private InferenceResult resolveResult(ReviewCreateDTO dto, InferenceTask task) {
        if (dto.getInferenceResultId() != null) {
            InferenceResult result = inferenceResultMapper.selectById(dto.getInferenceResultId());
            if (result == null || !task.getId().equals(result.getTaskId())) {
                throw new BusinessException("识别结果不存在");
            }
            return result;
        }
        List<InferenceResult> results = inferenceResultMapper.selectByTaskId(task.getId());
        return results.isEmpty() ? null : results.get(0);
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
