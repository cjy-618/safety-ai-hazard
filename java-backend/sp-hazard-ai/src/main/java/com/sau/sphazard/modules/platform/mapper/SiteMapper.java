package com.sau.sphazard.modules.platform.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.platform.entity.Site;

import java.util.List;

public interface SiteMapper extends BaseMapper<Site> {

    List<Site> selectEnabledList();
}
