package com.example.vccyb.model.Entity;


import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("product")
@Data
public class ProductEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private String category;

    private BigDecimal price;

    private Integer stock;

    @TableField("is_on_sale")
    private Boolean onSale; // MyBatis-Plus 会自动处理 TINYINT(1) <-> Boolean

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;
}
