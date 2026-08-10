package com.sau.sphazard.modules.platform.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.modules.dict.mapper.DataSourceMapper;
import com.sau.sphazard.modules.dict.mapper.HazardLevelMapper;
import com.sau.sphazard.modules.platform.mapper.ModelVersionMapper;
import com.sau.sphazard.modules.platform.mapper.SiteMapper;
import com.sau.sphazard.modules.platform.vo.OptionVO;
import com.sau.sphazard.modules.platform.vo.PlatformOptionsVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform")
public class PlatformOptionsController {

    private final DataSourceMapper dataSourceMapper;
    private final SiteMapper siteMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final HazardLevelMapper hazardLevelMapper;

    public PlatformOptionsController(DataSourceMapper dataSourceMapper,
                                     SiteMapper siteMapper,
                                     ModelVersionMapper modelVersionMapper,
                                     HazardLevelMapper hazardLevelMapper) {
        this.dataSourceMapper = dataSourceMapper;
        this.siteMapper = siteMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.hazardLevelMapper = hazardLevelMapper;
    }

    @GetMapping("/options")
    public ApiResult<PlatformOptionsVO> options() {
        PlatformOptionsVO vo = new PlatformOptionsVO();
        vo.setDataSources(dataSourceMapper.selectEnabledList().stream()
                .map(item -> new OptionVO(item.getId(), item.getSourceName()))
                .toList());
        vo.setSites(siteMapper.selectEnabledList().stream()
                .map(item -> new OptionVO(item.getId(), item.getSiteName()))
                .toList());
        vo.setModelVersions(modelVersionMapper.selectEnabledList().stream()
                .map(item -> new OptionVO(item.getId(), item.getModelName() + " " + item.getVersionTag()))
                .toList());
        vo.setHazardLevels(hazardLevelMapper.selectEnabledList().stream()
                .map(item -> new OptionVO(item.getId(), item.getLevelName()))
                .toList());
        return ApiResult.success(vo);
    }
}
