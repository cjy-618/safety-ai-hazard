package com.sau.sphazard.modules.recognition.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.recognition.entity.InferenceTask;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface InferenceTaskMapper extends BaseMapper<InferenceTask> {

    InferenceTask selectByBizId(@Param("bizId") String bizId);

    InferenceTask selectByTaskNo(@Param("taskNo") String taskNo);

    InferenceTask selectLatestByMediaId(@Param("mediaId") Long mediaId);

    long countToday();

    long countAll();

    List<Map<String, Object>> selectStatusCounts();

    List<InferenceTask> selectLatest(@Param("limit") Integer limit);

    int updateStatusById(@Param("id") Long id, @Param("status") String status);
}
