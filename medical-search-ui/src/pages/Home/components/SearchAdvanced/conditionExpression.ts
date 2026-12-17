import type { DataSourceType } from './TemplateETable';

let rowSequence = 0;
export const newRowId = () => 'condition-' + (++rowSequence);

export const commonPrefix = (a: number[] = [], b: number[] = []) => {
  let length = 0;
  while (length < a.length && length < b.length && a[length] === b[length]) length++;
  return length;
};

export const groupPath = (row?: DataSourceType) => row?.groupPath || [];

const relations: Record<string, string> = {
  0: '=', 1: '!=', 2: '>', 3: '>=', 4: '<', 5: '<=',
  6: 'PREFIX', 7: 'IS NOT NULL', 10: 'LIKE', 11: 'BETWEEN', 12: '<>',
};

const quoteValue = (value: string) =>
  /[\[\]()"\\]|(?:^|\s)(?:AND|OR)(?:$|\s)/i.test(value) ? JSON.stringify(value) : value;

export const buildExpression = (rows: DataSourceType[]) => rows.map((row, index) => {
  const path = groupPath(row);
  const open = path.length - commonPrefix(groupPath(rows[index - 1]), path);
  const close = path.length - commonPrefix(path, groupPath(rows[index + 1]));
  const relation = relations[String(row.relation)] || '';
  const value = row.fieldVal || '';
  // Keep legacy wildcard matching, while using explicit operators for equality and all others.
  const condition = (row.selectField || '') + relation +
    (relation === 'IS NOT NULL' ? '' : quoteValue(relation === 'LIKE' ? '*' + value + '*' : value));
  return '('.repeat(open) + condition + ')'.repeat(close) +
    (index < rows.length - 1 ? (Number(row.logic) === 1 ? ' OR ' : ' AND ') : '');
}).join('');

export const validateRows = (rows: DataSourceType[]) => {
  if (!rows.length) return '请至少选择一个检索条件';
  if (rows.length > 256) return '最多支持 256 个检索条件';
  for (const row of rows) {
    if (!row.selectField || !relations[String(row.relation)]) return '请选择每个条件的关系符号';
    if (Number(row.relation) !== 7 && !row.fieldVal?.trim()) return '请输入每个条件的检索值';
    if (Number(row.relation) === 11) {
      const values = row.fieldVal?.split(',') || [];
      if (values.length !== 2 || values.some(value => !value.trim())) return '介于条件需要两个区间值';
    }
    if (groupPath(row).length > 32) return '条件分组最多嵌套 32 层';
  }
  return '';
};

export type ExpressionNode =
  | { type: 'condition'; field: string; relation: number; value: string }
  | { type: 'group'; logic: 'AND' | 'OR'; children: ExpressionNode[] };

type ExpressionField = {
  key?: string | number;
  tableName?: string;
  fieldName?: string;
  title?: string;
  dataType?: string;
  [key: string]: any;
};

class ConditionExpressionParser {
  private position = 0;
  private conditions = 0;

  constructor(private readonly source: string) {}

  parse(): ExpressionNode {
    const result = this.parseOr(0);
    this.skipWhitespace();
    if (this.position !== this.source.length) this.fail('括号不匹配或缺少 AND / OR');
    return result;
  }

  private parseOr(depth: number): ExpressionNode {
    const children = [this.parseAnd(depth)];
    while (this.consumeLogic('OR')) children.push(this.parseAnd(depth));
    return children.length === 1 ? children[0] : { type: 'group', logic: 'OR', children };
  }

  private parseAnd(depth: number): ExpressionNode {
    const children = [this.parsePrimary(depth)];
    while (this.consumeLogic('AND')) children.push(this.parsePrimary(depth));
    return children.length === 1 ? children[0] : { type: 'group', logic: 'AND', children };
  }

  private parsePrimary(depth: number): ExpressionNode {
    this.skipWhitespace();
    if (depth > 32) this.fail('条件分组最多嵌套 32 层');
    if (this.source[this.position] === '(') {
      this.position++;
      const result = this.parseOr(depth + 1);
      this.skipWhitespace();
      if (this.source[this.position] !== ')') this.fail('缺少右括号');
      this.position++;
      return result;
    }

    const start = this.position;
    let quoted = false;
    let escaped = false;
    let fieldClosed = false;
    let valueParentheses = 0;

    while (this.position < this.source.length) {
      const char = this.source[this.position];
      if (quoted) {
        if (escaped) escaped = false;
        else if (char === '\\') escaped = true;
        else if (char === '"') quoted = false;
        this.position++;
        continue;
      }
      if (fieldClosed && char === '"') {
        quoted = true;
        this.position++;
        continue;
      }
      if (valueParentheses === 0 &&
          (char === ')' || this.isLogicAt(this.position, 'AND') || this.isLogicAt(this.position, 'OR'))) break;
      if (char === ']') fieldClosed = true;
      else if (fieldClosed && char === '(') valueParentheses++;
      else if (fieldClosed && char === ')' && valueParentheses > 0) valueParentheses--;
      this.position++;
    }

    const condition = this.source.slice(start, this.position).trim();
    if (!condition || quoted || valueParentheses !== 0) this.fail('条件不完整');
    if (++this.conditions > 256) this.fail('最多支持 256 个检索条件');
    return this.parseCondition(condition);
  }

  private parseCondition(condition: string): ExpressionNode {
    const match = condition.match(
      /^\\[([^\\].]+)\\.([^\\]]+)\\]\\s*(IS\\s+NOT\\s+NULL|BETWEEN|PREFIX|LIKE|>=|<=|!=|<>|=|>|<)([\\s\\S]*)$/i,
    );
    if (!match) this.fail('条件格式错误，应为 [表名.字段名]关系符号检索值');

    const [, table, field, rawOperator, rawValue] = match;
    const operator = rawOperator.toUpperCase().replace(/\\s+/g, ' ');
    const relationByOperator: Record<string, number> = {
      '=': 0, '!=': 1, '>': 2, '>=': 3, '<': 4, '<=': 5,
      PREFIX: 6, 'IS NOT NULL': 7, LIKE: 10, BETWEEN: 11, '<>': 12,
    };
    const relation = relationByOperator[operator];
    let value = rawValue.trim();

    if (operator === 'IS NOT NULL') {
      if (value) this.fail('IS NOT NULL 后面不能填写检索值');
      value = '非空';
    } else {
      if (!value) this.fail('检索值不能为空');
      if (value.startsWith('"')) {
        try {
          value = JSON.parse(value);
          if (typeof value !== 'string') this.fail('引号内的检索值必须是字符串');
        } catch {
          this.fail('引号内的检索值格式不正确');
        }
      }
      if (operator === 'LIKE' && value.length >= 2 && value.startsWith('*') && value.endsWith('*')) {
        value = value.slice(1, -1);
      }
      if (operator === 'BETWEEN') {
        const values = value.split(',');
        if (values.length !== 2 || values.some(item => !item.trim())) this.fail('BETWEEN 需要两个区间值');
      }
    }
    return { type: 'condition', field: '[' + table + '.' + field + ']', relation, value };
  }

  private consumeLogic(logic: 'AND' | 'OR'): boolean {
    this.skipWhitespace();
    if (!this.isLogicAt(this.position, logic)) return false;
    this.position += logic.length;
    return true;
  }

  private isLogicAt(position: number, logic: string): boolean {
    const end = position + logic.length;
    return this.source.slice(position, end).toUpperCase() === logic
      && (position === 0 || /\\s|\\)/.test(this.source[position - 1]))
      && (end === this.source.length || /\\s|\\(/.test(this.source[end]));
  }

  private skipWhitespace() {
    while (this.position < this.source.length && /\\s/.test(this.source[this.position])) this.position++;
  }

  private fail(message: string): never {
    throw new Error(message + '（位置：' + (this.position + 1) + '）');
  }
}

export const validateExpression = (expression: string) => {
  if (!expression.trim()) return '表达式不能为空';
  try {
    new ConditionExpressionParser(expression).parse();
    return '';
  } catch (error) {
    return error instanceof Error ? error.message : '表达式格式不正确';
  }
};

export const expressionToRows = (expression: string, fields: ExpressionField[]): DataSourceType[] => {
  const tree = new ConditionExpressionParser(expression).parse();
  const rows: DataSourceType[] = [];
  let groupSequence = 0;

  const append = (node: ExpressionNode, path: number[], isRoot = false): { start: number; end: number } => {
    if (node.type === 'condition') {
      const match = node.field.match(/^\\[([^\\].]+)\\.([^\\]]+)\\]$/);
      const field = fields.find(item => (item.tableTitle === match?.[1] || item.tableName === match?.[1]) && item.fieldName === match?.[2]);
      if (!field || field.key == null) {
        throw new Error('字段「' + match?.[1] + '.' + match?.[2] + '」不在当前可选字段列表中，请先检查字段权限或分类');
      }
      rows.push({
        ...field,
        fieldId: String(field.key),
        rowId: newRowId(),
        selectField: node.field,
        relation: node.relation,
        fieldVal: node.value,
        logic: 0,
        groupPath: path,
      });
      return { start: rows.length - 1, end: rows.length - 1 };
    }

    const nextPath = isRoot ? path : [...path, ++groupSequence];
    let start = rows.length;
    let end = start;
    node.children.forEach((child, index) => {
      const range = append(child, nextPath);
      if (index > 0) rows[end].logic = node.logic === 'OR' ? 1 : 0;
      if (index === 0) start = range.start;
      end = range.end;
    });
    return { start, end };
  };

  append(tree, [], true);
  return rows;
};

