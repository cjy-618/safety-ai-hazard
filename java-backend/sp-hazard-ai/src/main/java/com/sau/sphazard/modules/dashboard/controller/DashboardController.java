package com.sau.sphazard.modules.dashboard.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.modules.collection.mapper.CollectBatchMapper;
import com.sau.sphazard.modules.dashboard.vo.DashboardSummaryVO;
import com.sau.sphazard.modules.dataset.mapper.DatasetItemMapper;
import com.sau.sphazard.modules.dict.mapper.HazardTypeMapper;
import com.sau.sphazard.modules.recognition.service.InferenceService;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;
import com.sau.sphazard.modules.recognition.mapper.InferenceTaskMapper;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import com.sau.sphazard.modules.review.mapper.ReviewRecordMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final CollectBatchMapper collectBatchMapper;
    private final RawMediaMapper rawMediaMapper;
    private final InferenceTaskMapper inferenceTaskMapper;
    private final ReviewRecordMapper reviewRecordMapper;
    private final DatasetItemMapper datasetItemMapper;
    private final HazardTypeMapper hazardTypeMapper;
    private final InferenceService inferenceService;

    public DashboardController(CollectBatchMapper collectBatchMapper,
                               RawMediaMapper rawMediaMapper,
                               InferenceTaskMapper inferenceTaskMapper,
                               ReviewRecordMapper reviewRecordMapper,
                               DatasetItemMapper datasetItemMapper,
                               HazardTypeMapper hazardTypeMapper,
                               InferenceService inferenceService) {
        this.collectBatchMapper = collectBatchMapper;
        this.rawMediaMapper = rawMediaMapper;
        this.inferenceTaskMapper = inferenceTaskMapper;
        this.reviewRecordMapper = reviewRecordMapper;
        this.datasetItemMapper = datasetItemMapper;
        this.hazardTypeMapper = hazardTypeMapper;
        this.inferenceService = inferenceService;
    }

    @GetMapping("/summary")
    public ApiResult<DashboardSummaryVO> summary() {
        DashboardSummaryVO vo = new DashboardSummaryVO();
        long mediaCount = rawMediaMapper.countAll();
        long reviewCount = reviewRecordMapper.countByStatus("PENDING")
                + reviewRecordMapper.countByStatus("PROCESSING")
                + reviewRecordMapper.countByStatus("CONFIRMED")
                + reviewRecordMapper.countByStatus("PASSED")
                + reviewRecordMapper.countByStatus("CORRECTED")
                + reviewRecordMapper.countByStatus("REJECTED");
        vo.setMetrics(List.of(
                new DashboardSummaryVO.MetricVO("采集批次", String.valueOf(collectBatchMapper.countAll()), "样本 " + mediaCount + " 条"),
                new DashboardSummaryVO.MetricVO("今日识别任务", String.valueOf(inferenceTaskMapper.countToday()), "累计任务 " + inferenceTaskMapper.countAll() + " 条"),
                new DashboardSummaryVO.MetricVO("待人工复核", String.valueOf(reviewRecordMapper.countPending()), "总复核 " + reviewCount + " 条"),
                new DashboardSummaryVO.MetricVO("数据集样本", String.valueOf(datasetItemMapper.countActive()), "隐患类型 " + hazardTypeMapper.countEnabled() + " 类")
        ));
        vo.setTaskStatus(buildTaskStatus());
        vo.setHazardDistribution(buildHazardDistribution());
        vo.setSystemStatus(buildSystemStatus());
        vo.setLatestTasks(buildLatestTasks());
        return ApiResult.success(vo);
    }

    private List<DashboardSummaryVO.TaskStatusVO> buildTaskStatus() {
        return List.of(
                new DashboardSummaryVO.TaskStatusVO("待复核", reviewRecordMapper.countByStatus("PENDING"), "#f59e0b"),
                new DashboardSummaryVO.TaskStatusVO("复核中", reviewRecordMapper.countByStatus("PROCESSING"), "#60a5fa"),
                new DashboardSummaryVO.TaskStatusVO("已确认", reviewRecordMapper.countByStatus("CONFIRMED"), "#10b981"),
                new DashboardSummaryVO.TaskStatusVO("已驳回", reviewRecordMapper.countByStatus("REJECTED"), "#93c5fd")
        );
    }

    private List<DashboardSummaryVO.HazardDistributionVO> buildHazardDistribution() {
        List<Map<String, Object>> rows = reviewRecordMapper.selectHazardRanking(3);
        long total = rows.stream().mapToLong(row -> longValue(row.get("count"))).sum();
        String[] colors = {"#2563eb", "#f59e0b", "#10b981"};
        return rows.stream().map(row -> {
            int index = rows.indexOf(row);
            long count = longValue(row.get("count"));
            int percent = total == 0 ? 0 : BigDecimal.valueOf(count)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP)
                    .intValue();
            return new DashboardSummaryVO.HazardDistributionVO(
                    stringValue(row.get("hazardTypeName")),
                    percent + "%",
                    Math.max(percent, 8) + "%",
                    colors[Math.min(index, colors.length - 1)]
            );
        }).toList();
    }

    private List<DashboardSummaryVO.SystemStatusVO> buildSystemStatus() {
        return List.of(
                new DashboardSummaryVO.SystemStatusVO("后端服务", "运行正常", "success"),
                new DashboardSummaryVO.SystemStatusVO("模型服务", "服务可用", "primary"),
                new DashboardSummaryVO.SystemStatusVO("MySQL 数据库", "连接正常", "success"),
                new DashboardSummaryVO.SystemStatusVO("Redis 缓存", "按需启用", "warning"),
                new DashboardSummaryVO.SystemStatusVO("对象存储", "OSS 已接入", "success"),
                new DashboardSummaryVO.SystemStatusVO("平台对接", "准备中", "warning")
        );
    }

    private List<DashboardSummaryVO.LatestTaskVO> buildLatestTasks() {
        return inferenceService.latestTasks(5).stream().map(task -> new DashboardSummaryVO.LatestTaskVO(
                task.getTaskNo(),
                task.getResults().stream().findFirst().map(InferenceResultVO::getHazardTypeName).orElse("图片识别"),
                task.getStatusText(),
                getTagType(task)
        )).toList();
    }

    private String getTagType(InferenceTaskVO task) {
        if ("SUCCESS".equals(task.getStatus())) {
            return "success";
        }
        if ("FAILED".equals(task.getStatus())) {
            return "danger";
        }
        if ("RUNNING".equals(task.getStatus())) {
            return "primary";
        }
        return "warning";
    }

    private long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private String stringValue(Object value) {
        return value == null ? "-" : String.valueOf(value);
    }
}
