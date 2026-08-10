package com.sau.sphazard.modules.review.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.review.entity.ReviewRecord;
import com.sau.sphazard.modules.review.vo.ReviewTaskVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface ReviewRecordMapper extends BaseMapper<ReviewRecord> {

    long countPending();

    long countByStatus(@Param("status") String status);

    List<Map<String, Object>> selectHazardRanking(@Param("limit") Integer limit);

    List<Map<String, Object>> selectRegionRisk(@Param("limit") Integer limit);

    List<ReviewTaskVO> selectTaskList(@Param("keyword") String keyword, @Param("status") String status);

    long countTaskList(@Param("keyword") String keyword, @Param("status") String status);

    List<ReviewTaskVO> selectTaskPage(@Param("keyword") String keyword,
                                      @Param("status") String status,
                                      @Param("offset") Integer offset,
                                      @Param("pageSize") Integer pageSize);

    ReviewTaskVO selectTaskByTaskId(@Param("taskId") Long taskId);

    ReviewRecord selectByTaskAndResult(@Param("taskId") Long taskId,
                                       @Param("inferenceResultId") Long inferenceResultId);

    int insertBatch(@Param("list") List<ReviewRecord> list);

    ReviewRecord selectByIdForUpdate(@Param("id") Long id);

    List<ReviewRecord> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    int batchClaim(@Param("ids") List<Long> ids,
                   @Param("reviewer") String reviewer,
                   @Param("reviewTime") LocalDateTime reviewTime);

    int updateDecision(ReviewRecord entity);
}
