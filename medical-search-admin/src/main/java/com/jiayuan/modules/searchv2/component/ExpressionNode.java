package com.jiayuan.modules.searchv2.component;

import com.jiayuan.common.constant.Symbol;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Logical expression, independent of the Elasticsearch execution plan. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExpressionNode {
    private QueryNode condition;
    private Symbol.LogicEnum logic;
    private List<ExpressionNode> children;

    static ExpressionNode leaf(QueryNode condition) {
        return new ExpressionNode(condition, null, null);
    }

    static ExpressionNode group(Symbol.LogicEnum logic, List<ExpressionNode> children) {
        return children.size() == 1 ? children.get(0) : new ExpressionNode(null, logic, children);
    }

    String singleIndex() {
        if (condition != null) {
            return condition.getIndexNameEn();
        }
        String index = children.get(0).singleIndex();
        if (index == null) {
            return null;
        }
        for (ExpressionNode child : children) {
            if (!index.equals(child.singleIndex())) {
                return null;
            }
        }
        return index;
    }

    /**
     * Combine same-index siblings within one logical group. Never merge across
     * a different logical operator: that would change the expression's meaning.
     */
    ExpressionNode plan() {
        if (condition != null) {
            return this;
        }
        Map<String, List<ExpressionNode>> byIndex = new LinkedHashMap<>();
        List<ExpressionNode> result = new ArrayList<>();
        for (ExpressionNode child : children) {
            ExpressionNode planned = child.plan();
            String index = planned.singleIndex();
            if (index == null) {
                result.add(planned);
            } else {
                byIndex.computeIfAbsent(index, key -> new ArrayList<>()).add(planned);
            }
        }
        byIndex.values().forEach(nodes -> result.add(group(logic, nodes)));
        return group(logic, result);
    }

    void collectIndexQueries(List<ExpressionNode> result) {
        if (singleIndex() != null) {
            result.add(this);
        } else {
            children.forEach(child -> child.collectIndexQueries(result));
        }
    }

    QueryNode firstCondition() {
        return condition != null ? condition : children.get(0).firstCondition();
    }
}
