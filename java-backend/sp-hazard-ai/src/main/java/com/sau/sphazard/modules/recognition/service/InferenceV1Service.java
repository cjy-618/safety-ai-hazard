package com.sau.sphazard.modules.recognition.service;

import com.sau.sphazard.modules.recognition.dto.InferenceTaskCreateDTO;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;

import java.util.List;

public interface InferenceV1Service {

    List<InferenceTaskVO> createTask(InferenceTaskCreateDTO dto);

    InferenceTaskVO getTask(String taskNo);

    List<InferenceResultVO> getResults(String taskNo);
}
