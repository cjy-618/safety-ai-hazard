package com.sau.sphazard.modules.dict.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.dict.entity.DataSource;

import java.util.List;

public interface DataSourceMapper extends BaseMapper<DataSource> {

    List<DataSource> selectEnabledList();
}
