import React, { useState, useRef, useEffect } from 'react';
import { history, useDispatch } from '@umijs/max';
import { Alert, Input, Transfer, Tree, Space, Button, Spin, message, Radio } from 'antd';
import { ProForm, ProFormInstance, ProFormRadio, ProFormSelect } from '@ant-design/pro-components';
import { difference } from 'lodash';
import {
    getPageClassify,
} from '@/services/fieldManage/table'
import {
    getTreeListData
} from '@/services/home/api'
import type { TransferItem } from 'antd/es/transfer';
import type { DataNode } from 'antd/es/tree';
import { setSessionVal } from '@/utils';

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

// 重新格式化 tree
const generateTree = (treeNodes: DataNode[] = [], checkedKeys: string[] = []): DataNode[] =>
    treeNodes.map(({ children, ...props }) => ({
        ...props,
        disabled: checkedKeys.includes(props.key as string),
        children: generateTree(children, checkedKeys),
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
    const [targetKeys, setTargetKeys] = useState<string[]>([])
    const [alreadyTableData, setAlreadyTableData] = useState<DataSourceType[]>([])// 已经选择的数据
    const [eTableFormData, setETableFormData] = useState<DataSourceType[]>([])
    const [pageLoading, setPageLoading] = useState(false)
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
            setTargetKeys([...new Set(rows.map(row => String(row.fieldId)))])
            setMode('visual')
            message.success('已转换为可视化条件')
        } catch (error) {
            message.warning(error instanceof Error ? error.message : '表达式无法转换为可视化条件')
        }
    }

    // 穿梭框回调
    const onChange = (keys: string[]) => {
        childRef.current?.clearTableData()
        // if (keys.length <= 20) {
        const targetKeyList = [...new Set(keys.map(String))]
        const list: DataSourceType[] = structuredClone(alreadyTableData.filter(row => targetKeyList.includes(String(row.fieldId))))
        const aleradyKeys = alreadyTableData.map(item => String(item.fieldId))
        const keyList = difference(targetKeyList, aleradyKeys)

        keyList.forEach(item => {
            saveTransferData.forEach((child: TransferItem) => {
                if (item === String(child.key) && !saveTreeData.some(parent => String(parent.key) === item)) {
                    list.push({
                        ...child,
                        fieldId: String(child.key),
                        rowId: newRowId(),
                        relation: 0,
                        logic:0,
                        selectField: '[' + getTreeNodeInfo(child.key!, saveTreeData)['title'] + '.' + child.fieldName + ']',
                    })
                }
            })
        })
        const selectedFields = [...new Set(list.map(row => String(row.fieldId)))]
        setTargetKeys(selectedFields)
        setAlreadyTableData(list)
        // } else {
        //     message.error('一次最多选20个字段')
        // }
    }

    // 编辑表格回调（删除、输入）
    const handleChange = (data: DataSourceType[]) => {
        const keys = data.map(item => String(item.fieldId))
        const keyList = [...new Set(keys)]
        
        setTargetKeys(keyList)
        setAlreadyTableData(data)// 已经选择的数据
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
                targetKeys={targetKeys}
                render={item => item.title!}
                showSelectAll={false}
                onChange={onChange}
                selectAllLabels={[<span>{targetKeys.length}/{saveTransferData.length}项</span>, <span>{alreadyTableData.length}项</span>]}
                titles={[<h4>选择字段</h4>, <h4>已选择结果</h4>]}
                oneWay
            >
                {
                    ({ direction, selectedKeys, onItemSelectAll, onItemSelect, filteredItems }) => {
                        if (direction === 'left') {
                            const checkedKeys = [...selectedKeys, ...targetKeys]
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
                                        checkable
                                        blockNode
                                        height={312}
                                        defaultExpandAll
                                        checkedKeys={checkedKeys}
                                        treeData={generateTree(treeData, targetKeys)}
                                        onCheck={(_, { node: { key, checked } }) => {
                                            const fatherList = treeData.filter(item => key === item.key)
                                            const isCheck = !checked
                                            // if (fatherList.length > 0) {
                                            const keys = _ as string[]
                                            const diffKeys = isCheck
                                                ? difference(keys, selectedKeys)
                                                : difference(selectedKeys, keys)

                                            onItemSelectAll(diffKeys as string[], isCheck)
                                            // } else {
                                            //     onItemSelect(key as string, isCheck);
                                            // }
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