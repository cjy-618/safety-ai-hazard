package com.sau.sphazard.modules.dashboard.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
public class DashboardSummaryVO {

    private List<MetricVO> metrics;

    private List<TaskStatusVO> taskStatus;

    private List<HazardDistributionVO> hazardDistribution;

    private List<SystemStatusVO> systemStatus;

    private List<LatestTaskVO> latestTasks;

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
    public static class TaskStatusVO {
        private String label;
        private Long count;
        private String color;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HazardDistributionVO {
        private String label;
        private String percent;
        private String width;
        private String color;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SystemStatusVO {
        private String label;
        private String value;
        private String tagType;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LatestTaskVO {
        private String code;
        private String type;
        private String status;
        private String tagType;
    }
}
