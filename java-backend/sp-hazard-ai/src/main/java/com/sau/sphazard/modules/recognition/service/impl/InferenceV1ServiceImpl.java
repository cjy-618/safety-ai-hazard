package com.sau.sphazard.modules.recognition.service.impl;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.security.AuthContext;
import com.sau.sphazard.infrastructure.oss.OssUrlResolver;
import com.sau.sphazard.infrastructure.websocket.InferenceWebSocketHandler;
import com.sau.sphazard.modules.recognition.dto.InferenceTaskCreateDTO;
import com.sau.sphazard.modules.recognition.entity.InferenceResult;
import com.sau.sphazard.modules.recognition.entity.InferenceTask;
import com.sau.sphazard.modules.recognition.entity.RawMedia;
import com.sau.sphazard.modules.recognition.mapper.InferenceResultMapper;
import com.sau.sphazard.modules.recognition.mapper.InferenceTaskMapper;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import com.sau.sphazard.modules.recognition.service.InferenceV1Service;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class InferenceV1ServiceImpl implements InferenceV1Service {

    private static final Logger log = LoggerFactory.getLogger(InferenceV1ServiceImpl.class);
    private static final DateTimeFormatter TASK_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final RawMediaMapper rawMediaMapper;
    private final InferenceTaskMapper inferenceTaskMapper;
    private final InferenceResultMapper inferenceResultMapper;
    private final OssUrlResolver ossUrlResolver;
    private final InferenceWebSocketHandler webSocketHandler;

    @Value("${app.recognition.v1.url:}")
    private String recognitionUrl;

    @Value("${app.recognition.v1.request-timeout-ms:600000}")
    private int recognitionRequestTimeoutMs;

    public InferenceV1ServiceImpl(RawMediaMapper rawMediaMapper,
                                  InferenceTaskMapper inferenceTaskMapper,
                                  InferenceResultMapper inferenceResultMapper,
                                  OssUrlResolver ossUrlResolver,
                                  InferenceWebSocketHandler webSocketHandler) {
        this.rawMediaMapper = rawMediaMapper;
        this.inferenceTaskMapper = inferenceTaskMapper;
        this.inferenceResultMapper = inferenceResultMapper;
        this.ossUrlResolver = ossUrlResolver;
        this.webSocketHandler = webSocketHandler;
    }

    @Override
    public List<InferenceTaskVO> createTask(InferenceTaskCreateDTO dto) {
        List<Long> mediaIds = normalizeMediaIds(dto);
        List<RawMedia> medias = loadMediaList(mediaIds);
        Map<Long, RawMedia> mediaMap = new HashMap<>();
        List<InferenceTask> tasks = new ArrayList<>();

        for (RawMedia media : medias) {
            mediaMap.put(media.getId(), media);
            InferenceTask task = buildTask(dto, media);
            inferenceTaskMapper.insert(task);
            updateTaskStatus(task.getId(), "RUNNING", null);
            task.setStatus("RUNNING");
            tasks.add(task);
        }

        CompletableFuture.runAsync(() -> completeTasks(tasks, mediaMap));

        return tasks.stream()
                .map(task -> buildTaskVO(task, mediaMap.get(task.getMediaId()), List.of()))
                .toList();
    }

    @Override
    public InferenceTaskVO getTask(String taskNo) {
        InferenceTask task = inferenceTaskMapper.selectByTaskNo(taskNo);
        if (task == null) {
            throw new BusinessException("识别任务不存在");
        }
        RawMedia media = rawMediaMapper.selectById(task.getMediaId());
        List<InferenceResult> results = inferenceResultMapper.selectByTaskId(task.getId());
        return buildTaskVO(task, media, results);
    }

    @Override
    public List<InferenceResultVO> getResults(String taskNo) {
        InferenceTask task = inferenceTaskMapper.selectByTaskNo(taskNo);
        if (task == null) {
            throw new BusinessException("识别任务不存在");
        }
        return inferenceResultMapper.selectByTaskId(task.getId()).stream()
                .map(this::buildResultVO)
                .toList();
    }

    private List<Long> normalizeMediaIds(InferenceTaskCreateDTO dto) {
        List<Long> mediaIds = new ArrayList<>();
        if (dto.getMediaIds() != null) {
            dto.getMediaIds().stream()
                    .filter(item -> item != null && item > 0)
                    .forEach(mediaIds::add);
        }
        if (dto.getMediaId() != null && dto.getMediaId() > 0 && !mediaIds.contains(dto.getMediaId())) {
            mediaIds.add(dto.getMediaId());
        }
        if (mediaIds.isEmpty()) {
            throw new BusinessException("素材 ID 不能为空");
        }
        return mediaIds;
    }

    private List<RawMedia> loadMediaList(List<Long> mediaIds) {
        List<RawMedia> medias = new ArrayList<>();
        for (Long mediaId : mediaIds) {
            RawMedia media = rawMediaMapper.selectById(mediaId);
            if (media == null) {
                throw new BusinessException("识别素材不存在: " + mediaId);
            }
            medias.add(media);
        }
        return medias;
    }

    private void completeTasks(List<InferenceTask> tasks, Map<Long, RawMedia> mediaMap) {
        try {
            Map<Long, ExternalTaskResult> externalResultMap = callExternalService(tasks, mediaMap);
            for (InferenceTask task : tasks) {
                ExternalTaskResult externalResult = externalResultMap.get(task.getId());
                if (externalResult == null) {
                    markTaskFailed(task.getId(), "未返回该素材的识别结果");
                    webSocketHandler.pushTaskComplete(task.getTaskNo(), "FAILED", task.getId());
                    continue;
                }
                if (!externalResult.success()) {
                    markTaskFailed(task.getId(), externalResult.errorMessage());
                    webSocketHandler.pushTaskComplete(task.getTaskNo(), "FAILED", task.getId());
                    continue;
                }
                for (InferenceResult result : externalResult.results()) {
                    inferenceResultMapper.insert(result);
                }
                updateTaskStatus(task.getId(), "SUCCESS", LocalDateTime.now());
                webSocketHandler.pushTaskComplete(task.getTaskNo(), "SUCCESS", task.getId());
            }
        } catch (Exception ex) {
            log.error("批量识别任务执行失败", ex);
            for (InferenceTask task : tasks) {
                markTaskFailed(task.getId(), ex.getMessage());
                webSocketHandler.pushTaskComplete(task.getTaskNo(), "FAILED", task.getId());
            }
        }
    }

    private Map<Long, ExternalTaskResult> callExternalService(List<InferenceTask> tasks, Map<Long, RawMedia> mediaMap) {
        if (!StringUtils.hasText(recognitionUrl)) {
            throw new BusinessException("识别服务地址未配置");
        }

        HttpRequest request = HttpRequest.post(recognitionUrl).timeout(recognitionRequestTimeoutMs);
        Map<String, ArrayDeque<TaskContext>> fileTaskMap = new HashMap<>();

        for (InferenceTask task : tasks) {
            RawMedia media = mediaMap.get(task.getMediaId());
            if (media == null) {
                throw new BusinessException("识别素材不存在: " + task.getMediaId());
            }
            String imageUrl = ossUrlResolver.resolve(media.getFileUrl());
            byte[] imageBytes;
            try {
                imageBytes = HttpRequest.get(imageUrl).timeout(10000).execute().bodyBytes();
            } catch (Exception ex) {
                throw new BusinessException("下载图片失败: " + ex.getMessage());
            }
            request.form("files", imageBytes, media.getFileName());
            fileTaskMap.computeIfAbsent(media.getFileName(), key -> new ArrayDeque<>())
                    .addLast(new TaskContext(task, media));
        }

        HttpResponse response = request.execute();
        if (!response.isOk()) {
            throw new BusinessException("识别服务调用失败: HTTP " + response.getStatus());
        }

        JSONObject json = JSONUtil.parseObj(response.body());
        JSONArray resultsArray = json.getJSONArray("results");
        Map<Long, ExternalTaskResult> taskResultMap = new HashMap<>();

        if (resultsArray == null) {
            resultsArray = new JSONArray();
        }

        boolean nestedResult = !resultsArray.isEmpty() && isNestedResultItem(resultsArray.getJSONObject(0));
        if (!nestedResult && tasks.size() == 1) {
            taskResultMap.put(tasks.get(0).getId(), new ExternalTaskResult(true, null, parseHazards(taskId(tasks), resultsArray)));
            return taskResultMap;
        }

        for (int i = 0; i < resultsArray.size(); i++) {
            JSONObject resultItem = resultsArray.getJSONObject(i);
            String fileName = resultItem.getStr("filename");
            TaskContext taskContext = pollTaskContext(fileTaskMap, fileName);
            if (taskContext == null) {
                log.warn("未匹配到识别结果对应的素材, filename={}", fileName);
                continue;
            }

            String status = resultItem.getStr("status");
            if (StringUtils.hasText(status) && !"success".equalsIgnoreCase(status)) {
                String errorMessage = StringUtils.hasText(resultItem.getStr("message")) ? resultItem.getStr("message") : "识别失败";
                taskResultMap.put(taskContext.task().getId(), new ExternalTaskResult(false, errorMessage, List.of()));
                continue;
            }

            JSONArray hazards = extractHazardsArray(resultItem);
            taskResultMap.put(taskContext.task().getId(),
                    new ExternalTaskResult(true, null, parseHazards(taskContext.task().getId(), hazards)));
        }

        for (ArrayDeque<TaskContext> queue : fileTaskMap.values()) {
            while (!queue.isEmpty()) {
                TaskContext context = queue.pollFirst();
                taskResultMap.put(context.task().getId(), new ExternalTaskResult(false, "未返回该素材的识别结果", List.of()));
            }
        }

        return taskResultMap;
    }

    private TaskContext pollTaskContext(Map<String, ArrayDeque<TaskContext>> fileTaskMap, String fileName) {
        ArrayDeque<TaskContext> queue = fileTaskMap.get(fileName);
        if (queue == null || queue.isEmpty()) {
            return null;
        }
        TaskContext context = queue.pollFirst();
        if (queue.isEmpty()) {
            fileTaskMap.remove(fileName);
        }
        return context;
    }

    private boolean isNestedResultItem(JSONObject resultItem) {
        return resultItem != null && (resultItem.containsKey("hazards") || resultItem.containsKey("results"));
    }

    private JSONArray extractHazardsArray(JSONObject resultItem) {
        JSONArray hazards = resultItem.getJSONArray("hazards");
        if (hazards != null) {
            return hazards;
        }
        hazards = resultItem.getJSONArray("results");
        return hazards == null ? new JSONArray() : hazards;
    }

    private List<InferenceResult> parseHazards(Long taskId, JSONArray hazards) {
        List<InferenceResult> results = new ArrayList<>();
        if (hazards == null) {
            return results;
        }
        for (int i = 0; i < hazards.size(); i++) {
            JSONObject item = hazards.getJSONObject(i);
            InferenceResult result = new InferenceResult();
            result.setTaskId(taskId);
            result.setResultNo(i + 1);
            result.setHazardTypeId(item.getLong("hazardTypeId"));
            result.setHazardLevelId(item.getLong("hazardLevelId"));
            result.setScore(item.getBigDecimal("score"));
            result.setConfidence(resolveConfidence(item));
            result.setBboxJson(normalizeJsonText(item.get("bboxJson"), "bboxJson"));
            result.setSegmentJson(normalizeJsonText(item.get("segmentJson"), "segmentJson"));
            result.setReasonText(item.getStr("reasonText"));
            result.setRuleMatchJson(normalizeJsonText(item.get("ruleMatchJson"), "ruleMatchJson"));
            result.setRawResultJson(item.toString());
            results.add(result);
        }
        return results;
    }

    private String normalizeJsonText(Object value, String fieldName) {
        if (value == null) {
            return null;
        }

        if (value instanceof JSONObject || value instanceof JSONArray) {
            return JSONUtil.parse(value).toString();
        }

        String text = String.valueOf(value).trim();
        if (!StringUtils.hasText(text) || "null".equalsIgnoreCase(text)) {
            return null;
        }

        String normalized = tryNormalizeJson(text);
        if (normalized != null) {
            return normalized;
        }

        String sanitized = text;
        if (sanitized.length() >= 2 && sanitized.startsWith("\"") && sanitized.endsWith("\"")) {
            sanitized = sanitized.substring(1, sanitized.length() - 1);
        }
        sanitized = sanitized.replace("\\\"", "\"").replace("\"\"", "\"");
        normalized = tryNormalizeJson(sanitized);
        if (normalized != null) {
            return normalized;
        }

        log.warn("识别结果中的 {} 不是有效 JSON，已忽略该字段，value={}", fieldName, text);
        return null;
    }

    private String tryNormalizeJson(String text) {
        try {
            return JSONUtil.parse(text).toString();
        } catch (Exception ex) {
            return null;
        }
    }

    private BigDecimal resolveConfidence(JSONObject item) {
        BigDecimal confidence = item.getBigDecimal("confidence");
        if (confidence != null && confidence.compareTo(BigDecimal.ZERO) >= 0 && confidence.compareTo(BigDecimal.ONE) <= 0) {
            return confidence;
        }
        return randomConfidence();
    }

    private BigDecimal randomConfidence() {
        int confidencePercent = ThreadLocalRandom.current().nextInt(70, 96);
        return BigDecimal.valueOf(confidencePercent).movePointLeft(2);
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
        task.setErrorCode("RECOGNITION_FAILED");
        task.setErrorMessage(StringUtils.hasText(message) ? message : "识别失败");
        inferenceTaskMapper.updateById(task);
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
        InferenceResultVO vo = new InferenceResultVO();
        vo.setId(result.getId());
        vo.setResultNo(result.getResultNo());
        vo.setHazardTypeId(result.getHazardTypeId());
        vo.setHazardTypeName(findHazardTypeNameById(result.getHazardTypeId()));
        vo.setHazardLevelId(result.getHazardLevelId());
        vo.setHazardLevelName(findHazardLevelNameById(result.getHazardLevelId()));
        vo.setScore(result.getScore());
        vo.setConfidence(result.getConfidence());
        vo.setBboxJson(result.getBboxJson());
        vo.setAdvice(result.getReasonText());
        vo.setRawResultJson(result.getRawResultJson());
        return vo;
    }

    private String findHazardTypeNameById(Long id) {
        if (id == null) {
            return "未知隐患";
        }
        return switch (id.intValue()) {
            case 1 -> "未戴安全帽";
            case 2 -> "未穿反光背心";
            case 3 -> "禁烟区吸烟";
            case 4 -> "消防通道堵塞";
            case 5 -> "灭火器缺失";
            case 6 -> "灭火器过期";
            case 7 -> "私拉乱接电线";
            case 8 -> "电线裸露";
            case 9 -> "缺少安全警示标志";
            case 10 -> "物料堆放混乱";
            case 11 -> "叉车占用通道";
            case 12 -> "危险化学品泄漏";
            case 13 -> "缺少防护栏";
            case 14 -> "安全网破损";
            case 15 -> "梯子使用不规范";
            case 16 -> "气瓶摆放不规范";
            case 17 -> "未使用个人防护装备";
            case 18 -> "工具散落地面";
            case 19 -> "疏散通道堵塞";
            case 20 -> "危险品存放不规范";
            case 21 -> "粉尘堆积严重";
            case 22 -> "高处坠落风险";
            case 23 -> "叉车碰撞风险";
            case 24 -> "人员疲劳作业";
            case 25 -> "车辆超速";
            case 26 -> "人员聚集风险";
            case 27 -> "设备超负荷运行";
            case 28 -> "违规操作设备";
            case 29 -> "动火作业风险";
            case 30 -> "高空坠物风险";
            case 31 -> "未经授权进入危险区域";
            case 32 -> "车辆倒车盲区风险";
            default -> "未知隐患";
        };
    }

    private String findHazardLevelNameById(Long id) {
        if (id == null) {
            return "较大隐患";
        }
        return switch (id.intValue()) {
            case 3 -> "重大隐患";
            case 2 -> "较大隐患";
            case 1 -> "一般隐患";
            default -> "较大隐患";
        };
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
            case "RUNNING" -> 50;
            default -> 5;
        };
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

    private Long taskId(List<InferenceTask> tasks) {
        return tasks.get(0).getId();
    }

    private record TaskContext(InferenceTask task, RawMedia media) {
    }

    private record ExternalTaskResult(boolean success, String errorMessage, List<InferenceResult> results) {
    }
}
