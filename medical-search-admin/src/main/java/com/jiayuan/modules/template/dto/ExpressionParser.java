package com.jiayuan.modules.template.dto;

import cn.hutool.core.collection.CollectionUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import com.jiayuan.common.constant.Symbol;
import com.jiayuan.common.utils.EnumExtendUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import com.jiayuan.common.exception.BizException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @Title: com.jiayuan.modules.template.dto
 * @Package: ExpressionParser
 * @Description: 表达式解析处理器
 * @Author: 李建奎
 * @Date: 创建时间 2024/11/7
 */
public class ExpressionParser {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static String quoteValue(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf('[') >= 0 || value.indexOf(']') >= 0 || value.indexOf('(') >= 0
                || value.indexOf(')') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\\') >= 0
                || value.matches("(?is).*(?:^|\\s)(?:AND|OR)(?:$|\\s).*")) {
            try {
                return MAPPER.writeValueAsString(value);
            } catch (JsonProcessingException e) {
                throw new BizException("模板检索值格式错误", e);
            }
        }
        return value;
    }



    /**
     * 表达式解析 优化过
     *
     * @param template
     */
    public static void parseExpressionOfOptimized(TemplateDTO template) {
        List<TemplateFieldDTO> fieldList = template.getTemplateFieldDTOList();
        TemplateSearchConfig config = TemplateSearchConfig.parse(template.getSearchConfig());
        if (config != null && config.getConditionGroups() != null) {
            template.setExpression(buildGroupedExpression(fieldList, config.getConditionGroups()));
            return;
        }

        Map<String, List<TemplateFieldDTO>> map = fieldList.stream().filter(field -> StrUtil.isNotBlank(field.getMainTableCode())).collect(Collectors.groupingBy(TemplateFieldDTO::getMainTableCode));
        Map<String, List<TemplateFieldDTO>> map1 = fieldList.stream().filter(field -> StrUtil.isBlank(field.getMainTableCode())).collect(Collectors.groupingBy(TemplateFieldDTO::getTableCode));

        // map 和 map1合并，key相同的value合并
        for (Map.Entry<String, List<TemplateFieldDTO>> entry : map1.entrySet()) {
            String key = entry.getKey();
            List<TemplateFieldDTO> value = entry.getValue();

            if (map.containsKey(key)) {
                // 如果 key 已经存在，合并值列表
                map.get(key).addAll(value);
            } else {
                // 如果 key 不存在，直接添加
                map.put(key, value);
            }
        }

        ConditionNode root = parseExpression(map, true);
        template.setExpression(root.toString());
    }


    /** Preserve explicit row order and grouping, rather than regrouping by table. */
    static String buildGroupedExpression(List<TemplateFieldDTO> fields, List<List<Integer>> groups) {
        if (fields == null || fields.size() != groups.size() || fields.isEmpty()) {
            throw new BizException("模板条件与分组数量不一致");
        }
        List<TemplateFieldDTO> sorted = fields.stream()
                .sorted(Comparator.comparing(TemplateFieldDTO::getSort, Comparator.nullsLast(Integer::compareTo)))
                .collect(Collectors.toList());
        StringBuilder expression = new StringBuilder();
        for (int i = 0; i < sorted.size(); i++) {
            List<Integer> path = groups.get(i);
            List<Integer> previous = i == 0 ? Collections.emptyList() : groups.get(i - 1);
            List<Integer> next = i + 1 == groups.size() ? Collections.emptyList() : groups.get(i + 1);
            TemplateFieldDTO field = sorted.get(i);
            Symbol.RelationalEnum relation = EnumExtendUtil.valueOf(Symbol.RelationalEnum.class, field.getRelation());
            expression.append("(".repeat(path.size() - TemplateSearchConfig.commonPrefix(previous, path)))
                    .append("[").append(field.getTableName()).append(".").append(field.getFieldName()).append("]")
                    .append(relation.getName());
            if (relation == Symbol.RelationalEnum.LIKE) {
                expression.append(quoteValue("*" + field.getFieldVal() + "*"));
            } else if (relation != Symbol.RelationalEnum.IS_NOT_NULL) {
                expression.append(quoteValue(field.getFieldVal()));
            }
            expression.append(")".repeat(path.size() - TemplateSearchConfig.commonPrefix(path, next)));
            if (i + 1 < sorted.size()) {
                expression.append(" ").append(EnumExtendUtil.valueOf(Symbol.LogicEnum.class, field.getLogic()).getName()).append(" ");
            }
        }
        return expression.toString();
    }

    /**
     * 表达式解析
     *
     * @param map
     * @param isTopLevel
     * @return
     */
    private static ConditionNode parseExpression(Map<String, List<TemplateFieldDTO>> map, boolean isTopLevel) {
        if (isTopLevel) {
            ConditionNode root = ConditionNode.builder().build();
            List<ConditionNode> childList = new ArrayList<>();
            //多表遍历
            for (Map.Entry<String, List<TemplateFieldDTO>> entry : map.entrySet()) {
                Map<String, List<TemplateFieldDTO>> collect = entry.getValue().stream().collect(Collectors.groupingBy(TemplateFieldDTO::getTableCode));
                childList.add(parseExpression(collect, false));
            }
            root.setLogicalOperator("root");
            root.setChildren(childList);
            return childList.size() == 1 ? childList.get(0) : root;
        } else {
            ConditionNode node = ConditionNode.builder().build();
            List<ConditionNode> childList = new ArrayList<>();
            //顶多两个表 主附表
            map.entrySet().forEach(entry -> {
                ConditionNode son = ConditionNode.builder().build();
                List<TemplateFieldDTO> value = entry.getValue();
                List<ConditionNode> collect = value.stream().map(field ->
                        ConditionNode.builder().field(field).logicalOperator(EnumExtendUtil.valueOf(Symbol.LogicEnum.class, field.getLogic()).getName()).build()
                ).collect(Collectors.toList());
                son.setChildren(collect);
                son.setLogicalOperator(collect.get(collect.size() - 1).getLogicalOperator());
                childList.add(collect.size() == 1 ? collect.get(0) : son);
            });
            node.setLogicalOperator(childList.get(childList.size() - 1).getLogicalOperator());
            node.setChildren(childList);
            return childList.size() == 1 ? childList.get(0) : node;
        }
    }


    /**
     * 获取没有处理的表达式
     *
     * @param template
     * @return
     */
    public void parseExpressionOfNotOptimized(TemplateDTO template) {
        List<TemplateFieldDTO> fieldList = template.getTemplateFieldDTOList();
        if (CollectionUtil.isNotEmpty(fieldList)) {
            fieldList = fieldList.stream().sorted(Comparator.comparing(TemplateFieldDTO::getSort, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
            StringBuilder expression = new StringBuilder();
            for (TemplateFieldDTO field : fieldList) {

                //优先级
                final Symbol.RelationalEnum relationalEnum = EnumExtendUtil.valueOf(Symbol.RelationalEnum.class, field.getRelation());
                final boolean isEq = Symbol.RelationalEnum.EQ.equals(relationalEnum) ||
                        Symbol.RelationalEnum.IS_NOT_NULL.equals(relationalEnum);
                final boolean isLike = Symbol.RelationalEnum.LIKE.equals(relationalEnum);
                //前缀模式组装
                if (isEq) {
                    expression.append(field.getFieldVal());
                } else if (isLike) {
                    expression.append("*" + field.getFieldVal() + "*");
                }
                expression.append("[");
                expression.append(field.getTableName());
                expression.append(".");
                expression.append(field.getFieldName());
                expression.append("]");
                //后缀模式组装
                if (!isEq && !isLike) {
                    expression.append(relationalEnum.getName());
                    expression.append(field.getFieldVal());
                }

                final Symbol.LogicEnum logicEnum = EnumExtendUtil.valueOf(Symbol.LogicEnum.class, field.getLogic());
                expression.append(" ");
                expression.append(logicEnum.getName());
                expression.append(" ");
            }
            template.setExpression(ReUtil.delLast("and|AND|OR|or", expression));

        }
    }
}
