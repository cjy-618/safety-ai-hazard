package com.sau.sphazard.modules.dataset.mapper;

import com.sau.sphazard.modules.dataset.entity.DatasetVersion;
import com.sau.sphazard.modules.dataset.vo.DatasetVersionVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface DatasetVersionMapper {

    @Select("select id, version_code as versionCode, version_name as versionName, sample_count as sampleCount, train_count as trainCount, val_count as valCount, test_count as testCount, frozen_flag as frozenFlag, description, created_at as createdAt from dataset_version where is_deleted = 0 order by created_at desc")
    List<DatasetVersionVO> selectList();

    @Select("select count(1) from dataset_version where is_deleted = 0")
    int countAll();

    @Insert("""
            insert into dataset_version (
                dataset_id, version_code, version_name, sample_count, train_count, val_count,
                test_count, build_strategy, frozen_flag, description, created_by
            ) values (
                #{datasetId}, #{versionCode}, #{versionName}, #{sampleCount}, #{trainCount}, #{valCount},
                #{testCount}, #{buildStrategy}, #{frozenFlag}, #{description}, #{createdBy}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DatasetVersion entity);

    @Update("update dataset_version set frozen_flag = #{frozenFlag}, description = #{description}, updated_at = now(3) where id = #{id} and is_deleted = 0")
    int updateStatus(@Param("id") Long id, @Param("frozenFlag") Integer frozenFlag, @Param("description") String description);
}
