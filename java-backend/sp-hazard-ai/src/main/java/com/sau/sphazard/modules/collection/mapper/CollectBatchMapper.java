package com.sau.sphazard.modules.collection.mapper;

import com.sau.sphazard.modules.collection.entity.CollectBatch;
import com.sau.sphazard.modules.collection.vo.CollectBatchVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CollectBatchMapper {

    @Select("""
            select cb.id,
                   cb.batch_no as batchNo,
                   cb.batch_name as batchName,
                   cb.source_id as sourceId,
                   coalesce(ds.source_name, '页面创建') as sourceName,
                   cb.site_id as siteId,
                   coalesce(s.site_name, cb.batch_name) as siteName,
                   cb.collector,
                   cb.status,
                   cb.total_count as totalCount,
                   cb.valid_count as validCount,
                   cb.created_at as createdAt
            from collect_batch cb
            left join data_source ds on cb.source_id = ds.id and ds.is_deleted = 0
            left join site s on cb.site_id = s.id and s.is_deleted = 0
            where cb.is_deleted = 0
              and (#{keyword} is null or #{keyword} = ''
                   or cb.batch_no like concat('%', #{keyword}, '%')
                   or cb.batch_name like concat('%', #{keyword}, '%')
                   or ds.source_name like concat('%', #{keyword}, '%')
                   or s.site_name like concat('%', #{keyword}, '%'))
            order by cb.created_at desc
    """)
    List<CollectBatchVO> selectList(@Param("keyword") String keyword);

    @Select("select count(1) from collect_batch where is_deleted = 0")
    long countAll();

    @Select("""
            select count(1)
            from collect_batch cb
            left join data_source ds on cb.source_id = ds.id and ds.is_deleted = 0
            left join site s on cb.site_id = s.id and s.is_deleted = 0
            where cb.is_deleted = 0
              and (#{keyword} is null or #{keyword} = ''
                   or cb.batch_no like concat('%', #{keyword}, '%')
                   or cb.batch_name like concat('%', #{keyword}, '%')
                   or ds.source_name like concat('%', #{keyword}, '%')
                   or s.site_name like concat('%', #{keyword}, '%'))
            """)
    long countList(@Param("keyword") String keyword);

    @Select("""
            select cb.id,
                   cb.batch_no as batchNo,
                   cb.batch_name as batchName,
                   cb.source_id as sourceId,
                   coalesce(ds.source_name, '页面创建') as sourceName,
                   cb.site_id as siteId,
                   coalesce(s.site_name, cb.batch_name) as siteName,
                   cb.collector,
                   cb.status,
                   cb.total_count as totalCount,
                   cb.valid_count as validCount,
                   cb.created_at as createdAt
            from collect_batch cb
            left join data_source ds on cb.source_id = ds.id and ds.is_deleted = 0
            left join site s on cb.site_id = s.id and s.is_deleted = 0
            where cb.is_deleted = 0
              and (#{keyword} is null or #{keyword} = ''
                   or cb.batch_no like concat('%', #{keyword}, '%')
                   or cb.batch_name like concat('%', #{keyword}, '%')
                   or ds.source_name like concat('%', #{keyword}, '%')
                   or s.site_name like concat('%', #{keyword}, '%'))
            order by cb.created_at desc
            limit #{offset}, #{pageSize}
            """)
    List<CollectBatchVO> selectPage(@Param("keyword") String keyword,
                                    @Param("offset") Integer offset,
                                    @Param("pageSize") Integer pageSize);

    @Select("select id, batch_no as batchNo, batch_name as batchName, source_id as sourceId, org_unit_id as orgUnitId, site_id as siteId, collect_date as collectDate, collector, status, total_count as totalCount, valid_count as validCount, invalid_count as invalidCount, duplicate_count as duplicateCount, remark, created_at as createdAt, updated_at as updatedAt, is_deleted as isDeleted from collect_batch where id = #{id} and is_deleted = 0")
    CollectBatch selectById(@Param("id") Long id);

    @Insert("""
            insert into collect_batch (
                batch_no, batch_name, source_id, org_unit_id, site_id, collect_date,
                collector, status, total_count, valid_count, invalid_count, duplicate_count, remark
            ) values (
                #{batchNo}, #{batchName}, #{sourceId}, #{orgUnitId}, #{siteId}, #{collectDate},
                #{collector}, #{status}, #{totalCount}, #{validCount}, #{invalidCount}, #{duplicateCount}, #{remark}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CollectBatch entity);

    @Update("update collect_batch set status = #{status}, updated_at = now(3) where id = #{id} and is_deleted = 0")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    @Update("update collect_batch set total_count = total_count + #{count}, valid_count = valid_count + #{count}, updated_at = now(3) where id = #{id} and is_deleted = 0")
    int incrementCount(@Param("id") Long id, @Param("count") Integer count);
}
