package com.sau.sphazard.modules.recognition.service;

import com.sau.sphazard.modules.recognition.dto.InferenceTaskCreateDTO;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;

import java.util.List;

public interface InferenceService {

    InferenceTaskVO createTask(InferenceTaskCreateDTO dto);

    InferenceTaskVO getTask(String taskNo);

    InferenceTaskVO latestTaskByMediaId(Long mediaId);

    List<InferenceResultVO> getResults(String taskNo);

    List<InferenceTaskVO> latestTasks(Integer limit);
}
