package com.sau.sphazard.modules.dict.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.api.PageVO;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.modules.dict.dto.HazardTypeSaveDTO;
import com.sau.sphazard.modules.dict.entity.HazardType;
import com.sau.sphazard.modules.dict.mapper.HazardLevelMapper;
import com.sau.sphazard.modules.dict.mapper.HazardTypeMapper;
import com.sau.sphazard.modules.dict.vo.HazardTypeVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/dict/hazard-types")
public class HazardTypeController {

    private final HazardTypeMapper hazardTypeMapper;
    private final HazardLevelMapper hazardLevelMapper;

    public HazardTypeController(HazardTypeMapper hazardTypeMapper, HazardLevelMapper hazardLevelMapper) {
        this.hazardTypeMapper = hazardTypeMapper;
        this.hazardLevelMapper = hazardLevelMapper;
    }

    @GetMapping
    public ApiResult<List<HazardTypeVO>> list(@RequestParam(required = false) String keyword) {
        return ApiResult.success(hazardTypeMapper.selectList(keyword));
    }

    @GetMapping("/page")
    public ApiResult<PageVO<HazardTypeVO>> page(@RequestParam(required = false) String keyword,
                                                @RequestParam(defaultValue = "1") Integer pageNum,
                                                @RequestParam(defaultValue = "10") Integer pageSize) {
        int safePageNum = safePageNum(pageNum);
        int safePageSize = safePageSize(pageSize);
        long total = hazardTypeMapper.countList(keyword);
        List<HazardTypeVO> rows = hazardTypeMapper.selectPage(keyword, offset(safePageNum, safePageSize), safePageSize);
        return ApiResult.success(PageVO.of(total, rows));
    }

    @PostMapping
    public ApiResult<Void> create(@Valid @RequestBody HazardTypeSaveDTO dto) {
        String typeCode = dto.getTypeCode().toUpperCase(Locale.ROOT);
        if (hazardTypeMapper.selectByTypeCode(typeCode) != null) {
            throw new BusinessException("隐患类型编码已存在");
        }
        hazardTypeMapper.insert(buildEntity(null, dto, typeCode));
        return ApiResult.success();
    }

    @PutMapping("/{id}")
    public ApiResult<Void> update(@PathVariable Long id, @Valid @RequestBody HazardTypeSaveDTO dto) {
        HazardType entity = buildEntity(id, dto, dto.getTypeCode().toUpperCase(Locale.ROOT));
        hazardTypeMapper.updateById(entity);
        return ApiResult.success();
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        hazardTypeMapper.deleteById(id);
        return ApiResult.success();
    }

    private HazardType buildEntity(Long id, HazardTypeSaveDTO dto, String typeCode) {
        if (hazardLevelMapper.selectById(dto.getDefaultLevelId()) == null) {
            throw new BusinessException("默认隐患等级不存在");
        }
        HazardType entity = new HazardType();
        entity.setId(id);
        entity.setTypeCode(typeCode);
        entity.setTypeName(dto.getTypeName());
        entity.setTypeCategory(dto.getTypeCategory());
        entity.setDefaultLevelId(dto.getDefaultLevelId());
        entity.setDescription(dto.getDescription());
        entity.setObjectType("ENVIRONMENT");
        entity.setBehaviorFlag(0);
        entity.setStatus("ENABLED");
        return entity;
    }

    private int safePageNum(Integer pageNum) {
        return Math.max(1, pageNum == null ? 1 : pageNum);
    }

    private int safePageSize(Integer pageSize) {
        return Math.max(1, Math.min(pageSize == null ? 10 : pageSize, 100));
    }

    private int offset(int pageNum, int pageSize) {
        return (pageNum - 1) * pageSize;
    }
}
