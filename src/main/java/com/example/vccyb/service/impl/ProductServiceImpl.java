package com.example.vccyb.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vccyb.mapper.ProductMapper;
import com.example.vccyb.model.Entity.ProductEntity;
import com.example.vccyb.service.ProductService;
import org.springframework.stereotype.Service;

@Service
public class ProductServiceImpl extends ServiceImpl<ProductMapper, ProductEntity> implements ProductService {

}
