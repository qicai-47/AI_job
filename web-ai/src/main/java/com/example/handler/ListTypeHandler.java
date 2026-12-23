package com.example.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * List 类型处理器
 * 将 List<String>转换为 JSON 数组字符串存储到数据库
 */
@MappedTypes(List.class)
public class ListTypeHandler extends BaseTypeHandler<List<String>> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, List<String> parameter, JdbcType jdbcType) throws SQLException {
        if (parameter == null || parameter.isEmpty()) {
            // 空列表设置为空 JSON 数组
            ps.setString(i, "[]");
        } else {
            // 构建标准 JSON 数组格式
            StringBuilder json = new StringBuilder("[");
            for (int idx = 0; idx < parameter.size(); idx++) {
                if (idx > 0) {
                    json.append(",");
                }
                // 每个元素用双引号包裹，并转义内部的双引号和反斜杠
                String value = parameter.get(idx);
                if (value != null) {
                    json.append("\"")
                      .append(value.replace("\\", "\\\\")
                                 .replace("\"", "\\\""))
                      .append("\"");
                } else {
                    json.append("null");
                }
            }
            json.append("]");
            ps.setString(i, json.toString());
        }
    }

    @Override
    public List<String> getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return parseStringToList(rs.getString(columnName));
    }

    @Override
    public List<String> getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return parseStringToList(rs.getString(columnIndex));
    }

    @Override
    public List<String> getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return parseStringToList(cs.getString(columnIndex));
    }

    /**
     * 将 JSON 数组字符串解析为 List
     * @param str 数据库中的 JSON 字符串，如 ["path1","path2"]
     * @return List<String>
     */
    private List<String> parseStringToList(String str) {
        if (str == null || str.trim().isEmpty()) {
            return null;
        }
        
        String content = str.trim();
        // 如果是 JSON 数组格式
        if (content.startsWith("[") && content.endsWith("]")) {
            // 移除方括号
            content = content.substring(1, content.length() - 1).trim();
            
            // 如果为空数组，返回空列表
            if (content.isEmpty()) {
                return new ArrayList<>();
            }
            
            // 使用正则表达式提取引号内的内容
            List<String> result = new ArrayList<>();
            Pattern pattern = Pattern.compile("\"([^\"]+)\"");
            Matcher matcher = pattern.matcher(content);
            while (matcher.find()) {
                result.add(matcher.group(1));
            }
            return result;
        } else {
            // 兼容旧的逗号分隔格式（向后兼容）
            return Arrays.asList(str.split(","));
        }
    }
}
