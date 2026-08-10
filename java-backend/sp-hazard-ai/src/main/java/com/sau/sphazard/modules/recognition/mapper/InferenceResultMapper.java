package com.sau.sphazard.modules.recognition.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.recognition.entity.InferenceResult;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface InferenceResultMapper extends BaseMapper<InferenceResult> {

    List<InferenceResult> selectByTaskId(@Param("taskId") Long taskId);

    List<Map<String, Object>> selectHazardDistribution();
}
