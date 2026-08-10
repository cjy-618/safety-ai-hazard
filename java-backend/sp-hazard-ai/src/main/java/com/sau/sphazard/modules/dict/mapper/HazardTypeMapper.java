package com.sau.sphazard.modules.dict.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.dict.entity.HazardType;
import com.sau.sphazard.modules.dict.vo.HazardTypeVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HazardTypeMapper extends BaseMapper<HazardType> {

    HazardType selectByTypeCode(@Param("typeCode") String typeCode);

    List<HazardType> selectByIds(@Param("ids") List<Long> ids);

    List<HazardTypeVO> selectList(@Param("keyword") String keyword);

    long countList(@Param("keyword") String keyword);

    List<HazardTypeVO> selectPage(@Param("keyword") String keyword,
                                  @Param("offset") Integer offset,
                                  @Param("pageSize") Integer pageSize);

    long countEnabled();
}
