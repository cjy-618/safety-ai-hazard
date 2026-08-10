package com.sau.sphazard.modules.recognition.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.modules.recognition.dto.InferenceTaskCreateDTO;
import com.sau.sphazard.modules.recognition.service.InferenceV1Service;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inference")
public class InferenceV1Controller {

    private final InferenceV1Service inferenceV1Service;

    public InferenceV1Controller(InferenceV1Service inferenceV1Service) {
        this.inferenceV1Service = inferenceV1Service;
    }

    @PostMapping("/tasks")
    public ApiResult<List<InferenceTaskVO>> createTask(@Valid @RequestBody InferenceTaskCreateDTO dto) {
        return ApiResult.success(inferenceV1Service.createTask(dto));
    }

    @GetMapping("/tasks/{taskNo}")
    public ApiResult<InferenceTaskVO> getTask(@PathVariable String taskNo) {
        return ApiResult.success(inferenceV1Service.getTask(taskNo));
    }

    @GetMapping("/tasks/{taskNo}/results")
    public ApiResult<List<InferenceResultVO>> getResults(@PathVariable String taskNo) {
        return ApiResult.success(inferenceV1Service.getResults(taskNo));
    }
}
