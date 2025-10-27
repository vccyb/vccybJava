package com.example.vccyb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.vccyb.model.Entity.ProductEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductMapper extends BaseMapper<ProductEntity> {
}
