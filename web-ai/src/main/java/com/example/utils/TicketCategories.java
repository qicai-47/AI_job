package com.example.utils;

import java.util.Set;

/**
 * 售后工单分类的受控词表（与 Python 侧 ALLOWED_TICKET_CATEGORIES 保持一致）。
 * 大模型输出只有在命中白名单时才允许写入数据库，否则工单保留“待分类”等待人工处理。
 */
public final class TicketCategories {

    public static final Set<String> ALLOWED = Set.of(
            "产品质量问题",
            "退换货服务",
            "维修服务",
            "使用指导",
            "物流配送",
            "售后服务态度",
            "价格与费用",
            "保修政策",
            "投诉与建议",
            "配件与耗材"
    );

    private TicketCategories() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String candidate = raw.trim();
        if (candidate.length() >= 2) {
            char first = candidate.charAt(0);
            char last = candidate.charAt(candidate.length() - 1);
            if ((first == '"' && last == '"') || (first == '“' && last == '”')
                    || (first == '‘' && last == '’')) {
                candidate = candidate.substring(1, candidate.length() - 1).trim();
            }
        }
        while (candidate.endsWith("。") || candidate.endsWith(".") || candidate.endsWith("！")
                || candidate.endsWith("!")) {
            candidate = candidate.substring(0, candidate.length() - 1).trim();
        }
        return ALLOWED.contains(candidate) ? candidate : null;
    }
}
