package com.sau.sphazard.modules.dict.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.dict.entity.HazardScene;

import java.util.List;

public interface HazardSceneMapper extends BaseMapper<HazardScene> {

    List<HazardScene> selectEnabledList();
}
