package com.craftsman.dto.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 匠人发货请求DTO
 */
@Data
public class ShipOrderRequest {

    @NotBlank(message = "物流公司不能为空")
    @Size(max = 64, message = "物流公司名称不能超过64字符")
    private String logisticsCompany;

    @NotBlank(message = "物流单号不能为空")
    @Size(max = 64, message = "物流单号不能超过64字符")
    private String trackingNo;
}