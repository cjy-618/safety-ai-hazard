package com.sau.sphazard.modules.recognition.service;

import com.sau.sphazard.modules.recognition.dto.MediaUploadDTO;
import com.sau.sphazard.modules.recognition.vo.MediaUploadVO;
import org.springframework.web.multipart.MultipartFile;

public interface MediaService {

    MediaUploadVO upload(MediaUploadDTO dto, MultipartFile file);
}
