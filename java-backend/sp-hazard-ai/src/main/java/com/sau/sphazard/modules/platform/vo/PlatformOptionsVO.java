package com.sau.sphazard.modules.platform.vo;

import lombok.Data;

import java.util.List;

@Data
public class PlatformOptionsVO {

    private List<OptionVO> dataSources;
    private List<OptionVO> sites;
    private List<OptionVO> modelVersions;
    private List<OptionVO> hazardLevels;
}
