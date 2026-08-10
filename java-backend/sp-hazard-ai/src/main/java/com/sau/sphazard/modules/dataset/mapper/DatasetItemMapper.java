package com.sau.sphazard.modules.dataset.mapper;

import com.sau.sphazard.modules.dataset.vo.DatasetItemVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface DatasetItemMapper {

    @Select("""
            select di.id,
                   di.media_id as mediaId,
                   rm.media_no as mediaNo,
                   rm.file_name as fileName,
                   rm.file_url as fileUrl,
                   di.item_status as itemStatus,
                   di.created_at as createdAt
            from dataset_item di
            join raw_media rm on di.media_id = rm.id and rm.is_deleted = 0
            where di.is_deleted = 0
              and di.item_status = 'ACTIVE'
              and (#{keyword} is null or #{keyword} = ''
                   or rm.media_no like concat('%', #{keyword}, '%')
                   or rm.file_name like concat('%', #{keyword}, '%'))
            order by di.created_at desc
            """)
    List<DatasetItemVO> selectList(@Param("keyword") String keyword);

    @Select("select count(1) from dataset_item where is_deleted = 0 and item_status = 'ACTIVE'")
    int countActive();

    @Select("""
            select count(1)
            from dataset_item di
            join raw_media rm on di.media_id = rm.id and rm.is_deleted = 0
            where di.is_deleted = 0
              and di.item_status = 'ACTIVE'
              and (#{keyword} is null or #{keyword} = ''
                   or rm.media_no like concat('%', #{keyword}, '%')
                   or rm.file_name like concat('%', #{keyword}, '%'))
            """)
    long countList(@Param("keyword") String keyword);

    @Select("""
            select di.id,
                   di.media_id as mediaId,
                   rm.media_no as mediaNo,
                   rm.file_name as fileName,
                   rm.file_url as fileUrl,
                   di.item_status as itemStatus,
                   di.created_at as createdAt
            from dataset_item di
            join raw_media rm on di.media_id = rm.id and rm.is_deleted = 0
            where di.is_deleted = 0
              and di.item_status = 'ACTIVE'
              and (#{keyword} is null or #{keyword} = ''
                   or rm.media_no like concat('%', #{keyword}, '%')
                   or rm.file_name like concat('%', #{keyword}, '%'))
            order by di.created_at desc
            limit #{offset}, #{pageSize}
            """)
    List<DatasetItemVO> selectPage(@Param("keyword") String keyword,
                                   @Param("offset") Integer offset,
                                   @Param("pageSize") Integer pageSize);

    @Select("select id from dataset_item where media_id = #{mediaId} and item_status = 'ACTIVE' and is_deleted = 0 limit 1")
    Long selectActiveIdByMediaId(@Param("mediaId") Long mediaId);

    @Insert("insert into dataset_item (dataset_version_id, media_id, item_status, remark) values (0, #{mediaId}, 'ACTIVE', #{remark})")
    int insert(@Param("mediaId") Long mediaId, @Param("remark") String remark);

    @Update("update dataset_item set item_status = 'REMOVED', updated_at = now(3) where id = #{id} and is_deleted = 0")
    int removeById(@Param("id") Long id);
}
