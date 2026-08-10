package com.sau.sphazard.modules.dict.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.dict.entity.HazardLevel;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HazardLevelMapper extends BaseMapper<HazardLevel> {

    List<HazardLevel> selectEnabledList();

    List<HazardLevel> selectByIds(@Param("ids") List<Long> ids);
}
