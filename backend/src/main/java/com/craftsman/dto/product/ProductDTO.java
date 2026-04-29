package com.craftsman.dto.product;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品响应DTO
 * 与前端Product类型对应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDTO {

    private String id;
    private String name;
    private BigDecimal price;
    private List<String> images;
    private String artisanId;
    private String artisanName;
    private String artisanAvatar;
    private Integer artisanFollowerCount;
    private String category;
    private List<String> material;
    private String style;
    private String description;
    private String story;
    private List<String> tags;
    private Double rating;
    private Integer reviewCount;
    private Integer salesCount;
    private Integer stock;
    private String status;
    private Long createdAt;
    private List<ReviewDTO> reviews;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReviewDTO {
        private String buyerName;
        private Integer rating;
        private String content;
        private Long reviewedAt;
    }
}
