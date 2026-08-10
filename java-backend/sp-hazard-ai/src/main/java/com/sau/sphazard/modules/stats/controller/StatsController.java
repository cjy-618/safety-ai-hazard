package com.sau.sphazard.modules.stats.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.modules.dict.mapper.HazardTypeMapper;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import com.sau.sphazard.modules.review.mapper.ReviewRecordMapper;
import com.sau.sphazard.modules.stats.vo.StatsSummaryVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final ReviewRecordMapper reviewRecordMapper;
    private final RawMediaMapper rawMediaMapper;
    private final HazardTypeMapper hazardTypeMapper;

    public StatsController(ReviewRecordMapper reviewRecordMapper,
                           RawMediaMapper rawMediaMapper,
                           HazardTypeMapper hazardTypeMapper) {
        this.reviewRecordMapper = reviewRecordMapper;
        this.rawMediaMapper = rawMediaMapper;
        this.hazardTypeMapper = hazardTypeMapper;
    }

    @GetMapping("/summary")
    public ApiResult<StatsSummaryVO> summary() {
        StatsSummaryVO vo = new StatsSummaryVO();
        vo.setMetrics(buildMetrics());
        vo.setRanking(buildRanking());
        vo.setRegionRisks(buildRegionRisks());
        return ApiResult.success(vo);
    }

    private List<StatsSummaryVO.MetricVO> buildMetrics() {
        long confirmed = reviewRecordMapper.countByStatus("CONFIRMED");
        long corrected = reviewRecordMapper.countByStatus("CORRECTED");
        long passed = reviewRecordMapper.countByStatus("PASSED");
        long rejected = reviewRecordMapper.countByStatus("REJECTED");
        long reviewed = confirmed + corrected + passed + rejected;
        long accepted = confirmed + corrected + passed;
        long pending = reviewRecordMapper.countByStatus("PENDING") + reviewRecordMapper.countByStatus("PROCESSING");
        long totalTasks = reviewed + pending;
        return List.of(
                new StatsSummaryVO.MetricVO("识别通过率", formatPercent(accepted, reviewed), "人工复核后统计"),
                new StatsSummaryVO.MetricVO("误报率", formatPercent(rejected, reviewed), "已驳回复核占比"),
                new StatsSummaryVO.MetricVO("待处理任务", String.valueOf(pending), "总任务 " + totalTasks + " 条"),
                new StatsSummaryVO.MetricVO("已入库素材", String.valueOf(rawMediaMapper.countAll()), "隐患类型 " + hazardTypeMapper.countEnabled() + " 类")
        );
    }

    private List<StatsSummaryVO.RankingVO> buildRanking() {
        List<Map<String, Object>> rows = reviewRecordMapper.selectHazardRanking(5);
        long total = rows.stream().mapToLong(row -> longValue(row.get("count"))).sum();
        return rows.stream().map(row -> {
            int index = rows.indexOf(row) + 1;
            long count = longValue(row.get("count"));
            return new StatsSummaryVO.RankingVO(
                    String.valueOf(index),
                    stringValue(row.get("hazardTypeName")),
                    String.valueOf(count),
                    formatPercent(count, total)
            );
        }).toList();
    }

    private List<StatsSummaryVO.RegionRiskVO> buildRegionRisks() {
        List<Map<String, Object>> rows = reviewRecordMapper.selectRegionRisk(5);
        return rows.stream().map(row -> {
            BigDecimal score = decimalValue(row.get("riskScore"));
            return new StatsSummaryVO.RegionRiskVO(
                    stringValue(row.get("siteName")),
                    getRiskText(score),
                    getRiskWidth(score),
                    getRiskColor(score)
            );
        }).toList();
    }

    private String formatPercent(long value, long total) {
        if (total == 0) {
            return "0%";
        }
        return BigDecimal.valueOf(value)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString() + "%";
    }

    private String getRiskText(BigDecimal score) {
        if (score.compareTo(BigDecimal.valueOf(80)) >= 0) {
            return "高风险";
        }
        if (score.compareTo(BigDecimal.valueOf(50)) >= 0) {
            return "中风险";
        }
        return "一般";
    }

    private String getRiskWidth(BigDecimal score) {
        int value = Math.min(Math.max(score.setScale(0, RoundingMode.HALF_UP).intValue(), 18), 92);
        return value + "%";
    }

    private String getRiskColor(BigDecimal score) {
        if (score.compareTo(BigDecimal.valueOf(80)) >= 0) {
            return "#ef4444";
        }
        if (score.compareTo(BigDecimal.valueOf(50)) >= 0) {
            return "#f59e0b";
        }
        return "#10b981";
    }

    private long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private BigDecimal decimalValue(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return BigDecimal.ZERO;
    }

    private String stringValue(Object value) {
        return value == null ? "-" : String.valueOf(value);
    }
}
