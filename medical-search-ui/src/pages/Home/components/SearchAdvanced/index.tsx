import React, { useState, useRef, useEffect } from 'react';
import { history, useDispatch } from '@umijs/max';
import { Alert, Input, Transfer, Tree, Space, Button, Spin, message, Radio } from 'antd';
import { ProForm, ProFormInstance, ProFormRadio, ProFormSelect } from '@ant-design/pro-components';
import {
    getPageClassify,
} from '@/services/fieldManage/table'
import {
    getTreeListData
} from '@/services/home/api'
import type { TransferItem } from 'antd/es/transfer';
import type { DataNode } from 'antd/es/tree';
import { getSessionVal, setSessionVal } from '@/utils';

import { buildExpression, expressionToRows, newRowId, validateExpression, validateRows } from './conditionExpression'
import TemplateETable, { DataSourceType, ConditionTableRef } from './TemplateETable'
import TemplateSave from './TemplateSave'
import './index.less'

const { Search } = Input

interface SearchHighLevelProps {
    isHome: boolean;
    initialExpression?: string;
    handleFinish: (val: string) => void;
}

// 重新格式化 tree。已选字段仍允许取消勾选或重新操作，不通过 disabled 限制交互。
const generateTree = (treeNodes: DataNode[] = []): DataNode[] =>
    treeNodes.map(({ children, ...props }) => ({
        ...props,
        children: generateTree(children),
    }))

const SearchHighLevel: React.FC<SearchHighLevelProps> = (props) => {
    const { isHome, handleFinish, initialExpression } = props
    const [mode, setMode] = useState<"visual" | "text">("visual")
    const [customExpression, setCustomExpression] = useState(initialExpression || "")
    const formRef = useRef<ProFormInstance>()
    const childRef = useRef<ConditionTableRef>(null)
    const dispatch = useDispatch()
    const [searchName, setSearchName] = useState('')
    const [saveTransferData, setSaveTransferData] = useState<TransferItem[]>([])
    const [transferData, setTransferData] = useState<TransferItem[]>([])
    const [classifyId, setClassifyId] = useState('')
    const [searchType, setSearchType] = useState(2)
    const [pageClassifyData, setPageClassifyData] = useState<API.CommonSelectType[]>([])
    const [saveTreeData, setSaveTreeData] = useState<HOMEAPI.TreeItemType[]>([])
    const [treeData, setTreeData] = useState<HOMEAPI.TreeItemType[]>([])
    const [alreadyTableData, setAlreadyTableData] = useState<DataSourceType[]>([])// 已经选择的数据
    const [eTableFormData, setETableFormData] = useState<DataSourceType[]>([])
    const [pageLoading, setPageLoading] = useState(false)
    const [fieldTreeReady, setFieldTreeReady] = useState(false)
    const restoredExpressionRef = useRef<string | null>(null)
    const previewData = buildExpression(alreadyTableData)
    const customExpressionError = mode === 'text' ? validateExpression(customExpression) : ''
    const [showModalForm, setShowModalForm] = useState(false)
    const transferDataSource: TransferItem[] = []
    const transferDataSource1: TransferItem[] = []
    // 得到 Transfer 的 ALL 数据
    const flatten = (list: DataNode[] = []) => {
        list.forEach((item: any) => {
            transferDataSource.push(item as TransferItem)
            if (item.children?.length) {
              const newChildren = item.children.map((child: any)=>{
                child.tableCode = item.tableCode
                child.tableName = item.tableName
                child.tableTitle = item.title
                return child
              })

              flatten(newChildren)
            }
        })
        return transferDataSource
    }

    // 得到 Transfer 的 ALL 数据，保存
    const flatten1 = (list: DataNode[] = []) => {
        list.forEach((item: any) => {
            transferDataSource1.push(item as TransferItem)
            if (item.children?.length) {
              const newChildren = item.children.map((child: any)=>{
                child.tableCode = item.tableCode
                child.tableName = item.tableName
                child.tableTitle = item.title
                return child
              })

              flatten1(newChildren)
            }
        })
        return transferDataSource1
    }
    
    // 获取 分类 数据
    const handlePageClassify = async () => {
        const { code, data } = await getPageClassify({ page: 1, limit: 50 })
        if (!code) {
            const list = data.list.map((item: { name: string, id: string }) => ({
                label: item.name,
                value: item.id
            }))
            setPageClassifyData(list)
            handleTreeList('', '')
        }
    }


    // 获取 tree 数据
    const handleTreeList = async (tableName: string, classifyIdVal: string) => {
        const paramsData = {
            classifyId: classifyIdVal,
            keyword: tableName,
            type: searchType
        }
        setPageLoading(true)
        const data = await getTreeListData(paramsData, ['tableName', 'tableCode', 'fieldList', 'fieldName', 'id'])
        
        setTreeData(data)
        setTransferData(flatten(data))
        setFieldTreeReady(true)
        if (!saveTransferData.length) {
            setSaveTreeData(data)
            setSaveTransferData(flatten1(data))
        }
        setPageLoading(false)
    }

    // 表单数据变化时
    const formChange = (e: any) => {
        if (e && e['type']) {
            const typeVal = e['type']
            setSearchType(typeVal)
            return
        }

        const classifyIdVal = formRef.current?.getFieldValue('classifyId')
        setClassifyId(classifyIdVal)
        setSearchName('')
        handleTreeList('', classifyIdVal)
    }

    // tree 搜索
    const handleSearch = (val: string) => {
        handleTreeList(val, classifyId)
    }

    // tree 搜索 change
    const searchValChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setSearchName(e.target.value)
    }

    // 保存模版完成
    const handleSaveTemFinish = () => {
        setShowModalForm(false)
    }


    // 检索/另存为模版（点击事件）
    const actionClick = (num: number) => {
        const expression = mode === 'text' ? customExpression.trim() : previewData
        const error = mode === 'visual' ? validateRows(alreadyTableData) : validateExpression(expression)
        if (error) {
            message.warning(error)
            return
        }
        if (num === 1) {
            if (isHome) {
                // 保存可视化条件原始行，重新打开时优先直接恢复，不依赖字段名反向匹配。
                if (mode === 'visual') {
                    setSessionVal('searchAdvancedState', {
                        expression,
                        rows: alreadyTableData,
                    })
                }
                // 同步父级搜索框状态，确保再次打开高级搜索时拿到本次提交的表达式。
                handleFinish(expression)
                setSessionVal('searchVal', expression)
                dispatch({ type: "searchModel/reset" })
                history.push({ pathname: '/home/searchList', search: '?searchParams=' + encodeURIComponent(expression) })
            } else {
                handleFinish(expression)
            }
        } else {
            setETableFormData(alreadyTableData)
            setShowModalForm(true)
        }
    }

    // 将自定义表达式解析为现有可视化条件行，复用已有条件组结构。
    const handleConvertToVisual = () => {
        try {
            const rows = expressionToRows(customExpression, saveTransferData as any[])
            setAlreadyTableData(rows)
            setMode('visual')
            message.success('已转换为可视化条件')
        } catch (error) {
            message.warning(error instanceof Error ? error.message : '表达式无法转换为可视化条件')
        }
    }

    // 点击字段即新增一条独立条件；同一字段允许重复添加。
    const addFieldCondition = (field: TransferItem) => {
        if (!field.fieldName) return
        const tableTitle = (field as any).tableTitle || getTreeNodeInfo(field.key!, saveTreeData).title
        const row: DataSourceType = {
            ...(field as any),
            fieldId: String(field.key),
            rowId: newRowId(),
            relation: 0,
            logic: 0,
            selectField: '[' + tableTitle + '.' + field.fieldName + ']',
            groupPath: [],
        }
        setAlreadyTableData(current => [...current, row])
    }

    // 编辑表格回调（删除、输入）
    const handleChange = (data: DataSourceType[]) => {
        setAlreadyTableData(data)
    }

    // 根据当前 tree key 获取 item 节点信息
    const getTreeNodeInfo = (key: string | number, list: HOMEAPI.TreeItemType[], isChild?: boolean) => {
        let nodeObj = {}
        list.forEach(item => {
            item.children?.forEach(child => {
                if (String(key) === String(child.key)) {
                    nodeObj = isChild ? { ...child } : { ...item }
                }
            })
        })

        return nodeObj as HOMEAPI.TreeItemType
    }
    useEffect(() => {
        handlePageClassify()
    }, [])

    // 优先恢复上次提交时保存的可视化条件行，避免仅凭表达式重新猜测字段元数据。
    useEffect(() => {
        if (!fieldTreeReady || !saveTransferData.length || restoredExpressionRef.current === (initialExpression || '')) return

        const expression = (initialExpression || '').trim()
        restoredExpressionRef.current = initialExpression || ''
        setCustomExpression(expression)

        if (!expression) {
            setAlreadyTableData([])
            setMode('visual')
            return
        }

        const saved = getSessionVal('searchAdvancedState') as
            { expression?: string; rows?: DataSourceType[] } | null
        if (saved?.expression === expression && Array.isArray(saved.rows) && saved.rows.length) {
            setAlreadyTableData(saved.rows.map(row => ({ ...row, groupPath: row.groupPath || [] })))
            setMode('visual')
            return
        }

        try {
            const rows = expressionToRows(expression, saveTransferData as any[])
            setAlreadyTableData(rows)
            setMode('visual')
        } catch {
            // 无法映射到当前字段列表时保留原始表达式，不丢失用户输入。
            setAlreadyTableData([])
            setMode('text')
        }
    }, [fieldTreeReady, initialExpression, saveTransferData])

    return (
        <Spin spinning={pageLoading}>
            <Radio.Group value={mode} onChange={event => {
                if (event.target.value === 'text') setCustomExpression(previewData)
                setMode(event.target.value)
            }} style={{ marginBottom: 12 }} optionType="button" buttonStyle="solid"
                options={[{ label: '可视化条件', value: 'visual' }, { label: '自定义表达式', value: 'text' }]} />
            {mode === 'text' ? (
                <>
                    <Space style={{ marginBottom: 8 }}>
                        <Button size="small" disabled={!previewData} onClick={() => setCustomExpression(previewData)}>
                            使用可视化条件
                        </Button>
                        <Button size="small" type="primary" disabled={!!customExpressionError}
                            onClick={handleConvertToVisual}>
                            转为可视化条件
                        </Button>
                    </Space>
                    <Input.TextArea rows={12} value={customExpression}
                        status={customExpressionError ? 'error' : undefined}
                        onChange={event => setCustomExpression(event.target.value)}
                        placeholder="([表名.字段名]=值 AND [表名.字段名]>10) OR ([表名.字段名]=值)" />
                    {customExpressionError && (
                        <Alert style={{ marginTop: 8 }} type="error" showIcon message={customExpressionError} />
                    )}
                </>
            ) : <><Transfer
                className="search-high-transfer"
                dataSource={transferData}
                targetKeys={[]}
                render={item => item.title!}
                showSelectAll={false}
                selectAllLabels={[
                    <span>{saveTransferData.filter(item => !!item.fieldName).length}项</span>,
                    <span>{alreadyTableData.length}项</span>
                ]}
                titles={[<h4>选择字段</h4>, <h4>已选择结果</h4>]}
                oneWay
            >
                {
                    ({ direction }) => {
                        if (direction === 'left') {
                            return (
                                <>
                                    <ProForm
                                        style={{ margin: '12px 4px 0 12px' }}
                                        formRef={formRef}
                                        layout="horizontal"
                                        submitter={false}
                                        onValuesChange={formChange}
                                    >
                                        <ProFormSelect
                                            name="classifyId"
                                            label="分类"
                                            showSearch
                                            placeholder="请选择"
                                            options={pageClassifyData}
                                        />
                                        <ProFormRadio.Group
                                            name="type"
                                            label="类型："
                                            fieldProps={{ defaultValue: 2 }}
                                            options={[
                                                {
                                                    label: '关键词',
                                                    value: 2,
                                                },
                                                {
                                                    label: '数据集',
                                                    value: 1,
                                                },
                                            ]}
                                        />
                                    </ProForm>
                                    <Search
                                        allowClear
                                        value={searchName}
                                        style={{ width: '95%', margin: '0 12px 12px 12px' }}
                                        placeholder="请输入名称进行搜索"
                                        onSearch={handleSearch}
                                        onChange={searchValChange}
                                    />
                                    <Tree
                                        blockNode
                                        height={312}
                                        defaultExpandAll
                                        selectedKeys={[]}
                                        treeData={generateTree(treeData)}
                                        onSelect={(_, { node }) => {
                                            const field = saveTransferData.find(item =>
                                                String(item.key) === String(node.key) && !!item.fieldName
                                            )
                                            if (field) addFieldCondition(field)
                                        }}
                                    />
                                </>
                            )
                        }
                        if (direction === 'right' && alreadyTableData.length > 0) {
                            return (
                                <TemplateETable
                                    ref={childRef}
                                    eTableData={alreadyTableData}
                                    handleChange={handleChange}
                                />
                            )
                        }
                    }

                }
            </Transfer>
            <div className='search-etable-preview-footer break-word'>
                {
                    <span>
                        检索条件结果预览：{previewData}
                    </span>
                }
            </div>
            </>}
            <div className="search-high-footer">
                <Space size="large">
                    <Button type="primary" onClick={() => actionClick(1)}>
                        开始检索
                    </Button>
                    <Button disabled={mode === 'text'} onClick={() => actionClick(2)}>
                        另存为模版
                    </Button>
                </Space>
            </div>

            <TemplateSave
                showModalForm={showModalForm}
                list={eTableFormData}
                expression={previewData}
                handleFinish={handleSaveTemFinish}
            />
        </Spin>
    )
}

export default SearchHighLevel;