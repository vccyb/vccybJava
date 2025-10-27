package com.example.vccyb.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.vccyb.model.Entity.ProductEntity;
import com.example.vccyb.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping("/{id}")
    public ResponseEntity<ProductEntity> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getById(id));
    }

    /**
     * 分页查询商品列表，支持筛选条件
     * @param page 分页对象，自动封装分页参数
     * @param category 商品类别筛选条件（可选）
     * @param minPrice 最低价格筛选条件（可选）
     * @param maxPrice 最高价格筛选条件（可选）
     * @param minStock 最低库存筛选条件（可选）
     * @param onSale 是否在售筛选条件（可选）
     * @return 分页结果
     */
    @GetMapping("/list")
    public ResponseEntity<IPage<ProductEntity>> getProductPage(
            Page<ProductEntity> page,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) Integer minStock,
            @RequestParam(required = false) Boolean onSale) {
        
        QueryWrapper<ProductEntity> queryWrapper = new QueryWrapper<>();
        
        // 添加筛选条件
        if (category != null && !category.isEmpty()) {
            queryWrapper.like("category", category);
        }
        
        if (minPrice != null) {
            queryWrapper.ge("price", minPrice);
        }
        
        if (maxPrice != null) {
            queryWrapper.le("price", maxPrice);
        }
        
        if (minStock != null) {
            queryWrapper.ge("stock", minStock);
        }
        
        if (onSale != null) {
            queryWrapper.eq("is_on_sale", onSale);
        }
        
        IPage<ProductEntity> productPage = productService.page(page, queryWrapper);
        return ResponseEntity.ok(productPage);
    }
}