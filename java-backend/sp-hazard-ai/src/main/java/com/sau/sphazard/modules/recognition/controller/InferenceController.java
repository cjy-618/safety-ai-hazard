package com.sau.sphazard.modules.recognition.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.modules.recognition.dto.InferenceTaskCreateDTO;
import com.sau.sphazard.modules.recognition.service.InferenceService;
import com.sau.sphazard.modules.recognition.vo.InferenceResultVO;
import com.sau.sphazard.modules.recognition.vo.InferenceTaskVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/inference")
public class InferenceController {

    private final InferenceService inferenceService;

    public InferenceController(InferenceService inferenceService) {
        this.inferenceService = inferenceService;
    }

    @PostMapping("/tasks")
    public ApiResult<InferenceTaskVO> createTask(@Valid @RequestBody InferenceTaskCreateDTO dto) {
        return ApiResult.success(inferenceService.createTask(dto));
    }

    @GetMapping("/tasks")
    public ApiResult<List<InferenceTaskVO>> latestTasks(@RequestParam(defaultValue = "10") Integer limit) {
        return ApiResult.success(inferenceService.latestTasks(limit));
    }

    @GetMapping("/tasks/{taskNo}")
    public ApiResult<InferenceTaskVO> getTask(@PathVariable String taskNo) {
        return ApiResult.success(inferenceService.getTask(taskNo));
    }

    @GetMapping("/media/{mediaId}/latest-task")
    public ApiResult<InferenceTaskVO> latestTaskByMediaId(@PathVariable Long mediaId) {
        return ApiResult.success(inferenceService.latestTaskByMediaId(mediaId));
    }

    @GetMapping("/tasks/{taskNo}/results")
    public ApiResult<List<InferenceResultVO>> getResults(@PathVariable String taskNo) {
        return ApiResult.success(inferenceService.getResults(taskNo));
    }
}
