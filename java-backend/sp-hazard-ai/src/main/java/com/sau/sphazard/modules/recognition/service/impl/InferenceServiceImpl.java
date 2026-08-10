package com.sau.sphazard.modules.recognition.service.impl;

import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.security.AuthContext;
import com.sau.sphazard.infrastructure.oss.OssUrlResolver;
import com.sau.sphazard.modules.recognition.dto.InferenceTaskCreateDTO;
import com.sau.sphazard.modules.recognition.entity.InferenceResult;
import com.sau.sphazard.modules.recognition.entity.InferenceTask;
import com.sau.sphazard.modules.recognition.entity.RawMedia;
import com.sau.sphazard.modules.recognition.mapper.InferenceResultMapper;
import com.sau.sphazard.modules.recognition.mapper.InferenceTaskMapper;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import com.sau.sphazard.modules.recognition.service.InferenceService;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class InferenceServiceImpl implements InferenceService {

    private static final DateTimeFormatter TASK_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final List<HazardCandidate> HAZARD_CANDIDATES = List.of(
            new HazardCandidate(1L, "未戴安全帽", 3L, "高", "建议立即提醒人员佩戴安全帽，并复核现场 PPE 管理要求。"),
            new HazardCandidate(2L, "未穿反光背心", 2L, "中", "建议补充反光背心穿戴检查，提升施工区域可视性。"),
            new HazardCandidate(4L, "消防通道堵塞", 3L, "高", "建议立即清理消防通道，确保疏散路线畅通。"),
            new HazardCandidate(10L, "物料堆放混乱", 2L, "中", "建议按区域整理物料，避免占用通道或形成绊倒风险。"),
            new HazardCandidate(13L, "缺少防护栏", 3L, "高", "建议补齐临边围挡和警示标识，复核高处作业防护措施。"),
            new HazardCandidate(9L, "缺少安全警示标志", 1L, "低", "建议补充安全警示标识，保持现场风险提示清晰可见。")
    );

    private final RawMediaMapper rawMediaMapper;
    private final InferenceTaskMapper inferenceTaskMapper;
    private final InferenceResultMapper inferenceResultMapper;
    private final OssUrlResolver ossUrlResolver;

    public InferenceServiceImpl(RawMediaMapper rawMediaMapper,
                                InferenceTaskMapper inferenceTaskMapper,
                                InferenceResultMapper inferenceResultMapper,
                                OssUrlResolver ossUrlResolver) {
        this.rawMediaMapper = rawMediaMapper;
        this.inferenceTaskMapper = inferenceTaskMapper;
        this.inferenceResultMapper = inferenceResultMapper;
        this.ossUrlResolver = ossUrlResolver;
    }

    @Override
    public InferenceTaskVO createTask(InferenceTaskCreateDTO dto) {
        RawMedia media = rawMediaMapper.selectById(dto.getMediaId());
        if (media == null) {
            throw new BusinessException("识别素材不存在");
        }

        InferenceTask task = buildTask(dto, media);
        inferenceTaskMapper.insert(task);
        updateTaskStatus(task.getId(), "RUNNING", null);
        CompletableFuture.runAsync(() -> completeTask(task.getId()));

        InferenceTask savedTask = inferenceTaskMapper.selectById(task.getId());
        return buildTaskVO(savedTask, media, List.of());
    }

    @Override
    public InferenceTaskVO getTask(String taskNo) {
        InferenceTask task = inferenceTaskMapper.selectByTaskNo(taskNo);
        if (task == null) {
            throw new BusinessException("识别任务不存在");
        }
        RawMedia media = rawMediaMapper.selectById(task.getMediaId());
        return buildTaskVO(task, media, inferenceResultMapper.selectByTaskId(task.getId()));
    }

    @Override
    public InferenceTaskVO latestTaskByMediaId(Long mediaId) {
        RawMedia media = rawMediaMapper.selectById(mediaId);
        if (media == null) {
            throw new BusinessException("识别素材不存在");
        }
        InferenceTask task = inferenceTaskMapper.selectLatestByMediaId(mediaId);
        if (task == null) {
            return null;
        }
        return buildTaskVO(task, media, inferenceResultMapper.selectByTaskId(task.getId()));
    }

    @Override
    public List<InferenceResultVO> getResults(String taskNo) {
        InferenceTask task = inferenceTaskMapper.selectByTaskNo(taskNo);
        if (task == null) {
            throw new BusinessException("识别任务不存在");
        }
        return inferenceResultMapper.selectByTaskId(task.getId()).stream().map(this::buildResultVO).toList();
    }

    @Override
    public List<InferenceTaskVO> latestTasks(Integer limit) {
        int safeLimit = Math.max(1, Math.min(limit == null ? 10 : limit, 100));
        return inferenceTaskMapper.selectLatest(safeLimit).stream()
                .map(task -> buildTaskVO(task, rawMediaMapper.selectById(task.getMediaId()), inferenceResultMapper.selectByTaskId(task.getId())))
                .toList();
    }

    private void completeTask(Long taskId) {
        try {
            sleepRandom();
            if (!inferenceResultMapper.selectByTaskId(taskId).isEmpty()) {
                updateTaskStatus(taskId, "SUCCESS", LocalDateTime.now());
                return;
            }
            List<InferenceResult> results = buildRandomResults(taskId);
            for (InferenceResult result : results) {
                inferenceResultMapper.insert(result);
            }
            updateTaskStatus(taskId, "SUCCESS", LocalDateTime.now());
        } catch (Exception ex) {
            markTaskFailed(taskId, ex.getMessage());
        }
    }

    private InferenceTask buildTask(InferenceTaskCreateDTO dto, RawMedia media) {
        InferenceTask task = new InferenceTask();
        task.setTaskNo(generateTaskNo());
        task.setBizId(StringUtils.hasText(dto.getBizId()) ? dto.getBizId() : task.getTaskNo());
        task.setMediaId(media.getId());
        task.setOrgUnitId(media.getOrgUnitId() == null ? 0L : media.getOrgUnitId());
        task.setSiteId(media.getSiteId());
        task.setRequestSource(StringUtils.hasText(dto.getRequestSource()) ? dto.getRequestSource() : "API");
        task.setPromptText(buildPromptText(dto));
        task.setModelVersionId(dto.getModelVersionId());
        task.setStatus("INIT");
        task.setRetryCount(0);
        task.setRequestedBy(AuthContext.currentUsername("system"));
        task.setRequestedAt(LocalDateTime.now());
        return task;
    }

    private void updateTaskStatus(Long taskId, String status, LocalDateTime finishedAt) {
        InferenceTask task = new InferenceTask();
        task.setId(taskId);
        task.setStatus(status);
        task.setFinishedAt(finishedAt);
        inferenceTaskMapper.updateById(task);
    }

    private void markTaskFailed(Long taskId, String message) {
        InferenceTask task = new InferenceTask();
        task.setId(taskId);
        task.setStatus("FAILED");
        task.setFinishedAt(LocalDateTime.now());
        task.setErrorCode("SIMULATION_FAILED");
        task.setErrorMessage(StringUtils.hasText(message) ? message : "识别失败");
        inferenceTaskMapper.updateById(task);
    }

    private List<InferenceResult> buildRandomResults(Long taskId) {
        int count = randomBetween(1, 3);
        List<HazardCandidate> candidates = new ArrayList<>(HAZARD_CANDIDATES);
        java.util.Collections.shuffle(candidates);
        List<InferenceResult> results = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            HazardCandidate candidate = candidates.get(index);
            BigDecimal confidence = BigDecimal.valueOf(randomBetween(78, 98)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            InferenceResult result = new InferenceResult();
            result.setTaskId(taskId);
            result.setResultNo(index + 1);
            result.setHazardTypeId(candidate.hazardTypeId());
            result.setHazardLevelId(candidate.hazardLevelId());
            result.setScore(confidence.multiply(BigDecimal.valueOf(100)));
            result.setConfidence(confidence);
            result.setBboxJson(buildBboxJson());
            result.setReasonText(candidate.advice());
            result.setRawResultJson(buildRawResultJson(candidate, confidence));
            results.add(result);
        }
        return results;
    }

    private InferenceTaskVO buildTaskVO(InferenceTask task, RawMedia media, List<InferenceResult> results) {
        InferenceTaskVO vo = new InferenceTaskVO();
        vo.setId(task.getId());
        vo.setTaskNo(task.getTaskNo());
        vo.setBizId(task.getBizId());
        vo.setMediaId(task.getMediaId());
        vo.setMediaNo(media == null ? null : media.getMediaNo());
        vo.setSourceId(media == null ? null : media.getSourceId());
        vo.setSiteId(task.getSiteId());
        vo.setRequestSource(task.getRequestSource());
        vo.setModelVersionId(task.getModelVersionId());
        vo.setFileUrl(media == null ? null : ossUrlResolver.resolve(media.getFileUrl()));
        vo.setStatus(task.getStatus());
        vo.setStatusText(getStatusText(task.getStatus()));
        vo.setProgress(getProgress(task.getStatus()));
        vo.setPromptText(task.getPromptText());
        vo.setRequestedAt(task.getRequestedAt());
        vo.setFinishedAt(task.getFinishedAt());
        vo.setResults(results.stream().map(this::buildResultVO).toList());
        return vo;
    }

    private InferenceResultVO buildResultVO(InferenceResult result) {
        HazardCandidate candidate = findCandidate(result.getHazardTypeId(), result.getHazardLevelId());
        InferenceResultVO vo = new InferenceResultVO();
        vo.setId(result.getId());
        vo.setResultNo(result.getResultNo());
        vo.setHazardTypeId(result.getHazardTypeId());
        vo.setHazardTypeName(candidate.hazardTypeName());
        vo.setHazardLevelId(result.getHazardLevelId());
        vo.setHazardLevelName(candidate.hazardLevelName());
        vo.setScore(result.getScore());
        vo.setConfidence(result.getConfidence());
        vo.setBboxJson(result.getBboxJson());
        vo.setAdvice(result.getReasonText());
        vo.setRawResultJson(result.getRawResultJson());
        return vo;
    }

    private HazardCandidate findCandidate(Long hazardTypeId, Long hazardLevelId) {
        return HAZARD_CANDIDATES.stream()
                .filter(candidate -> candidate.hazardTypeId().equals(hazardTypeId))
                .findFirst()
                .orElse(new HazardCandidate(0L, "未知隐患", hazardLevelId == null ? 2L : hazardLevelId, "中", "建议人工复核该识别结果。"));
    }

    private String getStatusText(String status) {
        return switch (status) {
            case "INIT" -> "排队中";
            case "RUNNING" -> "识别中";
            case "SUCCESS" -> "已完成";
            case "FAILED" -> "识别失败";
            default -> status;
        };
    }

    private Integer getProgress(String status) {
        return switch (status) {
            case "SUCCESS", "FAILED" -> 100;
            case "RUNNING" -> randomBetween(35, 75);
            default -> 5;
        };
    }

    private String buildBboxJson() {
        int x = randomBetween(5, 55);
        int y = randomBetween(8, 55);
        int width = randomBetween(18, 40);
        int height = randomBetween(18, 42);
        return "{\"x\":" + x + ",\"y\":" + y + ",\"w\":" + width + ",\"h\":" + height + "}";
    }

    private String buildRawResultJson(HazardCandidate candidate, BigDecimal confidence) {
        return "{\"hazardTypeName\":\"" + candidate.hazardTypeName()
                + "\",\"hazardLevelName\":\"" + candidate.hazardLevelName()
                + "\",\"confidence\":" + confidence
                + ",\"simulated\":true}";
    }

    private String buildPromptText(InferenceTaskCreateDTO dto) {
        List<String> parts = new ArrayList<>();
        if (StringUtils.hasText(dto.getPromptText())) {
            parts.add(dto.getPromptText());
        }
        if (StringUtils.hasText(dto.getDetectMode())) {
            parts.add("识别模式：" + dto.getDetectMode());
        }
        if (dto.getConfidenceThreshold() != null) {
            parts.add("置信度阈值：" + dto.getConfidenceThreshold());
        }
        if (StringUtils.hasText(dto.getReviewPolicy())) {
            parts.add("复核策略：" + dto.getReviewPolicy());
        }
        return parts.isEmpty() ? null : String.join("；", parts);
    }

    private String generateTaskNo() {
        return "INF-" + LocalDateTime.now().format(TASK_NO_FORMATTER) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void sleepRandom() {
        try {
            Thread.sleep(randomBetween(1200, 4200));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException("识别任务被中断");
        }
    }

    private int randomBetween(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private record HazardCandidate(Long hazardTypeId, String hazardTypeName, Long hazardLevelId, String hazardLevelName, String advice) {
    }
}
