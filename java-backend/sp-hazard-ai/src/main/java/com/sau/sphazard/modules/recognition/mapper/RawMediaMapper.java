package com.sau.sphazard.modules.recognition.mapper;

import com.sau.sphazard.common.mapper.BaseMapper;
import com.sau.sphazard.modules.recognition.entity.RawMedia;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RawMediaMapper extends BaseMapper<RawMedia> {

    long countAll();

    long countList(@Param("keyword") String keyword);

    RawMedia selectByFileHash(@Param("fileHash") String fileHash);

    RawMedia selectByIdForUpdate(@Param("id") Long id);

    List<RawMedia> selectList(@Param("keyword") String keyword, @Param("limit") Integer limit);

    List<RawMedia> selectPage(@Param("keyword") String keyword,
                              @Param("offset") Integer offset,
                              @Param("pageSize") Integer pageSize);

    int batchInsert(@Param("list") List<RawMedia> list);
}
