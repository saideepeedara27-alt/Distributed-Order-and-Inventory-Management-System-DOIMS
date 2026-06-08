package com.doims.dto;

import java.util.List;

public record DashboardResponse(
    long totalOrders,
    long placedOrders,
    long failedOrders,
    long cancelledOrders,
    long pendingOrders,
    List<ProductResponse> products,
    List<OrderResponse> recentOrders
) {
}
