package com.craftsman.dto.product;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 创建商品请求 DTO
 */
@Data
public class CreateProductRequest {

    /**
     * 商品名称（必填）
     */
    private String name;

    /**
     * 副标题/卖点
     */
    private String subTitle;

    /**
     * 分类ID（必填）
     */
    private Long categoryId;

    /**
     * 最低价（必填）
     */
    private BigDecimal priceMin;

    /**
     * 主图URL列表
     */
    private List<String> mainImages;

    /**
     * 详情HTML
     */
    private String detailHtml;

    /**
     * 材质标签
     */
    private List<String> material;

    /**
     * 风格
     */
    private String style;

    /**
     * 主题标签
     */
    private List<String> tags;

    /**
     * 类型: 1-成品, 2-支持定制
     */
    private Integer type = 1;
}
