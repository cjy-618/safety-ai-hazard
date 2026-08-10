package com.sau.sphazard.modules.dict.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HazardTypeSaveDTO {

    @NotBlank(message = "类型编码不能为空")
    @Size(max = 64, message = "类型编码长度不能超过64")
    private String typeCode;

    @NotBlank(message = "类型名称不能为空")
    @Size(max = 128, message = "类型名称长度不能超过128")
    private String typeName;

    @NotBlank(message = "隐患类别不能为空")
    private String typeCategory;

    @NotNull(message = "默认等级不能为空")
    private Long defaultLevelId;

    @Size(max = 500, message = "说明长度不能超过500")
    private String description;
}
