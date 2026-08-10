package com.sau.sphazard.modules.stats.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
public class StatsSummaryVO {

    private List<MetricVO> metrics;

    private List<RankingVO> ranking;

    private List<RegionRiskVO> regionRisks;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetricVO {
        private String label;
        private String value;
        private String trend;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingVO {
        private String rank;
        private String name;
        private String count;
        private String percent;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegionRiskVO {
        private String label;
        private String risk;
        private String width;
        private String color;
    }
}
