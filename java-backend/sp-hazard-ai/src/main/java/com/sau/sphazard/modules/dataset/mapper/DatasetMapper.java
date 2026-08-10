package com.sau.sphazard.modules.dataset.mapper;

import com.sau.sphazard.modules.dataset.entity.Dataset;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DatasetMapper {

    @Select("select id, dataset_code as datasetCode, dataset_name as datasetName, dataset_type as datasetType, org_unit_id as orgUnitId, scene_scope as sceneScope, status, description, created_by as createdBy, updated_by as updatedBy, created_at as createdAt, updated_at as updatedAt, is_deleted as isDeleted from dataset where dataset_code = 'DEFAULT_DATASET' and is_deleted = 0 limit 1")
    Dataset selectDefault();

    @Insert("""
            insert into dataset (
                dataset_code, dataset_name, dataset_type, org_unit_id, scene_scope,
                status, description, created_by, updated_by
            ) values (
                #{datasetCode}, #{datasetName}, #{datasetType}, #{orgUnitId}, #{sceneScope},
                #{status}, #{description}, #{createdBy}, #{updatedBy}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Dataset entity);
}
