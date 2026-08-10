package com.sau.sphazard.modules.platform.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.platform.entity.ModelVersion;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ModelVersionMapper extends BaseMapper<ModelVersion> {

    ModelVersion selectOnlineById(@Param("id") Long id);

    List<ModelVersion> selectEnabledList();
}
