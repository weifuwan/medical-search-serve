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
