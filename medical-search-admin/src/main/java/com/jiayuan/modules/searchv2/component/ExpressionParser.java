package com.jiayuan.modules.searchv2.component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.jiayuan.common.constant.Symbol;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.searchv2.cache.MysqlMetaCache;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

@Component
public class ExpressionParser {
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    @Resource
    private MysqlMetaCache mysqlMetaCache;

    public ExpressionNode parse(String expression) {
        return new Parser(expression).parse();
    }

    private QueryNode parseCondition(String input) {
        int left = input.indexOf('[');
        int right = input.indexOf(']', left + 1);
        if (left < 0 || right < 0) {
            throw invalid("条件必须包含 [表名.字段名]");
        }
        String[] names = input.substring(left + 1, right).split("\\.", -1);
        if (names.length != 2 || names[0].isBlank() || names[1].isBlank()) {
            throw invalid("表名或字段名不正确");
        }
        String value;
        Symbol.RelationalEnum operator;
        if (left == 0) {
            String suffix = input.substring(right + 1).trim();
            operator = null;
            // Longer operators must be recognized before their prefixes.
            for (Symbol.RelationalEnum candidate : Symbol.RelationalEnum.values()) {
                String name = candidate.getName();
                if (suffix.regionMatches(true, 0, name, 0, name.length())
                        && (operator == null || name.length() > operator.getName().length())) {
                    operator = candidate;
                }
            }
            if (operator == null) {
                throw invalid("不支持的关系符号");
            }
            value = suffix.substring(operator.getName().length()).trim();
            if (value.startsWith("\"")) {
                try {
                    value = MAPPER.readValue(value, String.class);
                } catch (JsonProcessingException e) {
                    throw invalid("引号内的检索值格式不正确");
                }
            }
        } else {
            if (!input.substring(right + 1).isBlank()) {
                throw invalid("字段后存在多余内容");
            }
            value = input.substring(0, left).trim();
            if (value.endsWith("*") && !value.startsWith("*")) {
                operator = Symbol.RelationalEnum.PREFIX;
                value = value.substring(0, value.length() - 1);
            } else {
                operator = Symbol.RelationalEnum.getByRegex(value);
                if (operator == null) {
                    operator = Symbol.RelationalEnum.EQ;
                }
            }
        }
        if (operator == Symbol.RelationalEnum.PREFIX && value.startsWith("*")) {
            value = value.substring(1);
        }
        if (operator == Symbol.RelationalEnum.BETWEEN) {
            String[] bounds = value.split(",", -1);
            if (bounds.length != 2 || bounds[0].isBlank() || bounds[1].isBlank()) {
                throw invalid("BETWEEN 需要两个区间值");
            }
            value = bounds[0].trim() + "," + bounds[1].trim();
        }
        if (value.isBlank() && operator != Symbol.RelationalEnum.IS_NOT_NULL) {
            throw invalid("检索值不能为空");
        }
        TableFieldInfo metadata = mysqlMetaCache.findTableAndFieldCode(names[0], names[1]);
        if (metadata == null) {
            throw new BizException("表或字段不存在");
        }
        return QueryNode.builder().indexName(names[0]).indexNameEn(metadata.getTableCode())
                .fieldName(names[1]).fieldNameEn(metadata.getFieldCode()).fieldType(metadata.getFieldType())
                .operator(operator).value(value).build();
    }

    private static BizException invalid(String message) {
        return new BizException("检索表达式错误：" + message);
    }

    /** OR := AND (OR AND)*; AND := primary (AND primary)*. */
    private final class Parser {
        private final String input;
        private int pos;
        private int conditions;

        private Parser(String input) {
            this.input = input == null ? "" : input;
        }

        ExpressionNode parse() {
            ExpressionNode result = or(0);
            skipWhitespace();
            if (pos != input.length()) {
                throw invalid("括号不匹配或缺少 AND / OR");
            }
            return result;
        }

        private ExpressionNode or(int depth) {
            List<ExpressionNode> nodes = new ArrayList<>();
            nodes.add(and(depth));
            while (consumeLogic("OR")) {
                nodes.add(and(depth));
            }
            return ExpressionNode.group(Symbol.LogicEnum.OR, nodes);
        }

        private ExpressionNode and(int depth) {
            List<ExpressionNode> nodes = new ArrayList<>();
            nodes.add(primary(depth));
            while (consumeLogic("AND")) {
                nodes.add(primary(depth));
            }
            return ExpressionNode.group(Symbol.LogicEnum.AND, nodes);
        }

        private ExpressionNode primary(int depth) {
            skipWhitespace();
            if (depth > 32) {
                throw invalid("条件分组最多嵌套 32 层");
            }
            if (pos < input.length() && input.charAt(pos) == '(') {
                pos++;
                ExpressionNode node = or(depth + 1);
                skipWhitespace();
                if (pos >= input.length() || input.charAt(pos++) != ')') {
                    throw invalid("缺少右括号");
                }
                return node;
            }
            int start = pos;
            boolean field = false;
            boolean seenField = false;
            boolean quoted = false;
            boolean escaped = false;
            int valueParens = 0;
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (quoted) {
                    if (escaped) {
                        escaped = false;
                    } else if (c == '\\') {
                        escaped = true;
                    } else if (c == '"') {
                        quoted = false;
                    }
                    pos++;
                    continue;
                }
                if (!field && seenField && c == '"') {
                    quoted = true;
                    pos++;
                    continue;
                }
                if (!field && valueParens == 0
                        && (c == ')' || isLogic("AND") || isLogic("OR"))) {
                    break;
                }
                if (c == '[') {
                    if (field || seenField) {
                        throw invalid("条件之间缺少 AND / OR");
                    }
                    field = true;
                } else if (c == ']') {
                    if (!field) {
                        throw invalid("字段括号不匹配");
                    }
                    field = false;
                    seenField = true;
                } else if (!field && c == '(') {
                    valueParens++;
                } else if (!field && c == ')' && valueParens > 0) {
                    valueParens--;
                }
                pos++;
            }
            if (field || quoted || valueParens != 0 || start == pos || ++conditions > 256) {
                throw invalid("条件不完整或条件数量超过 256");
            }
            return ExpressionNode.leaf(parseCondition(input.substring(start, pos).trim()));
        }

        private void skipWhitespace() {
            while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
                pos++;
            }
        }

        private boolean consumeLogic(String logic) {
            skipWhitespace();
            if (!isLogic(logic)) {
                return false;
            }
            pos += logic.length();
            return true;
        }

        private boolean isLogic(String logic) {
            int end = pos + logic.length();
            return input.regionMatches(true, pos, logic, 0, logic.length())
                    && (pos == 0 || Character.isWhitespace(input.charAt(pos - 1)) || input.charAt(pos - 1) == ')')
                    && (end == input.length() || Character.isWhitespace(input.charAt(end)) || input.charAt(end) == '(');
        }
    }
}
