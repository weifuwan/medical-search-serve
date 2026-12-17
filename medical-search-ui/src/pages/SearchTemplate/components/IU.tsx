import React, { forwardRef, useEffect, useImperativeHandle, useRef, useState } from 'react';
import { ProForm, ProFormInstance, ProFormRadio, ProFormText } from '@ant-design/pro-components';
import { Input, Transfer, Tree, message, Spin, Radio, Select } from 'antd';
import { difference } from 'lodash';
import { getPageClassify } from '@/services/fieldManage/table';
import {
    getTreeListData
} from '@/services/home/api'
import {
    getTemplateInfo,
    iuTemplate
} from '@/services/searchTemplate/api'
import type { TransferItem } from 'antd/es/transfer';
import type { DataNode } from 'antd/es/tree';

import { buildExpression, newRowId, validateRows } from '../../Home/components/SearchAdvanced/conditionExpression'
import TemplateETable, { DataSourceType, ConditionTableRef } from '../../Home/components/SearchAdvanced/TemplateETable'
import SearchConfigEditor from './SearchConfigEditor'
import {
    defaultSearchConfig, readSearchConfig,
} from '@/services/searchTemplate/searchConfig'
import type { TemplateSearchConfig } from '@/services/searchTemplate/searchConfig'
import './IU.less'

const { Search } = Input

interface IUProps {
    isUpdate?: boolean;
    templateId: string | number;
    handleFinish: () => void;
}

export interface IUEditorRef {
    submit: () => void;
}

// 重新格式化 tree
const generateTree = (treeNodes: DataNode[] = [], checkedKeys: string[] = []): DataNode[] =>
    treeNodes.map(({ children, ...props }) => ({
        ...props,
        disabled: checkedKeys.includes(props.key as string),
        children: generateTree(children, checkedKeys),
    }))

const IU = forwardRef<IUEditorRef, IUProps>((props, ref) => {
    const { isUpdate, templateId, handleFinish } = props
    const childRef = useRef<ConditionTableRef>(null)
    const templateFormRef = useRef<ProFormInstance>()
    const [classifyId, setClassifyId] = useState('')
    const [searchType, setSearchType] = useState(2)
    const [searchName, setSearchName] = useState('')
    const [saveTransferData, setSaveTransferData] = useState<TransferItem[]>([])
    const [transferData, setTransferData] = useState<TransferItem[]>([])
    const [pageClassifyData, setPageClassifyData] = useState<API.CommonSelectType[]>([])
    const [saveTreeData, setSaveTreeData] = useState<HOMEAPI.TreeItemType[]>([])
    const [treeData, setTreeData] = useState<HOMEAPI.TreeItemType[]>([])
    const [targetKeys, setTargetKeys] = useState<string[]>([])
    const [alreadyTableData, setAlreadyTableData] = useState<DataSourceType[]>([])// 已经选择的数据
    const previewData = buildExpression(alreadyTableData)
    const [searchConfig, setSearchConfig] = useState<TemplateSearchConfig>({
        ...defaultSearchConfig,
        columns: [],
    })
    const [pageLoading, setPageLoading] = useState(false)
    // const [isShowPreview, setIsShowPreview] = useState(false)
    // const [previewLoading, setPreviewLoading] = useState(false)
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
            isUpdate ? handleTemplateInfo(saveTreeData.length > 0 ? saveTreeData : data) : ''
        }
        setPageLoading(false)
    }

    const handleClassifyChange = (value?: string) => {
        const nextValue = value || ''
        setClassifyId(nextValue)
        setSearchName('')
        handleTreeList('', nextValue)
    }

    const handleSearchTypeChange = (type: number) => {
        setSearchType(type)
    }

    // tree 搜索
    const handleSearch = (val: string) => {
        handleTreeList(val, classifyId)
    }

    // tree 搜索 change
    const searchValChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setSearchName(e.target.value)
    }


    // 预览模版(备注：暂时弃用)
    // const handlePreviewTemplate = async (formValues: STEMPLATEAPI.TemplateListItem, tableValues: DataSourceType[]) => {
    //     const paramsData: STEMPLATEAPI.IUTemplateItem = {
    //         id: isUpdate ? templateId : '',
    //         useScope: formValues.useScope,
    //         templateName: formValues.templateName,
    //         templateFieldDTOList: tableValues.map((item: STEMPLATEAPI.TemplateField, index: number) => ({
    //             fieldId: String(item.fieldId),
    //             fieldName: item.title,
    //             fieldVal: item.fieldVal,
    //             logic: item.logic,
    //             relation: item.relation,
    //             sort: index,
    //         }))
    //     }
    //     const { code, data, msg } = await previewTemplate(paramsData)
    //     if (code === 0) {
    //         setPreviewData(data)
    //         setIsShowPreview(true)
    //     } else {
    //         message.error(msg)
    //     }
    //     setPreviewLoading(false)
    // }

    /**
     * 获取 修改模版信息
     * @param list 信息数据列表
     */
    const handleTemplateInfo = async (list: HOMEAPI.TreeItemType[]) => {
        const { code, data } = await getTemplateInfo({ id: templateId })
        if (code === 0) {
            templateFormRef.current?.setFieldsValue({
                templateName: data.templateName,
                useScope: data.useScope,
            })
            const config = readSearchConfig(data.searchConfig)
            setSearchConfig(config)
            const fields: STEMPLATEAPI.TemplateField[] = [...(data.templateFieldDTOList || [])].sort((a, b) => a.sort - b.sort)
            setAlreadyTableData(fields.map((item: STEMPLATEAPI.TemplateField, index) => ({
                ...item,
                rowId: newRowId(),
                groupPath: config.conditionGroups?.[index] || [],
                fieldId: String(item.fieldId),
                fieldVal: item.fieldVal,
                title: getTreeNodeInfo(item.fieldId, list, true)['title'],
                logic: item.logic,
                relation: item.relation,
                selectField: '[' + item.tableName + '.' + item.fieldName + ']'
                // selectField: '[' + getTreeNodeInfo(item.fieldId, list)['title'] + '.' + getTreeNodeInfo(item.fieldId, list, true)['title'] + ']',
            })))
            const keys = fields.map((item: STEMPLATEAPI.TemplateField) => item.fieldId)
            const keyList = [...new Set(keys.map(String))]
            setTargetKeys(keyList)
        }
        setPageLoading(false)
    }

    // 新增/修改
    const handleIUTemplate = async (formValues: STEMPLATEAPI.TemplateListItem, tableValues: DataSourceType[], isGoOn?: boolean) => {
        const paramsData: STEMPLATEAPI.IUTemplateItem = {
            id: isUpdate ? templateId : '',
            useScope: formValues.useScope,
            expression: previewData,
            searchConfig: JSON.stringify({ ...searchConfig, conditionGroups: tableValues.map(row => row.groupPath || []) }),
            templateName: formValues.templateName,
            templateFieldDTOList: tableValues.map((item, index) => ({
                id: '',
                fieldId: String(item.fieldId),
                fieldName: item.title,
                fieldVal: item.fieldVal || "",
                logic: item.logic ?? 0,
                relation: item.relation!,
                sort: index,
            }))
        }
        const { code, msg } = await iuTemplate(paramsData)
        if (code === 0) {
            isGoOn ? '' : handleFinish()
            message.success('保存成功')
        } else {
            message.error(msg)
        }
    }

    const submit = () => {
        templateFormRef.current?.validateFieldsReturnFormatValue?.().then((formValues: STEMPLATEAPI.TemplateListItem) => {
            const error = validateRows(alreadyTableData)
            if (error) {
                message.warning(error)
                return
            }
            handleIUTemplate(formValues, alreadyTableData, false)
        })
    }

    useImperativeHandle(ref, () => ({
        submit,
    }))

  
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
                        logic: 0,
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

    // 编辑表格回调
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
    }, [isUpdate])

    return (
        <Spin spinning={pageLoading} className="search-template-editor-spin">
            <div className="search-template-editor">
                <div className="search-template-scroll-body">
                    <div className="search-template-basic-section">
                    <ProForm<STEMPLATEAPI.TemplateListItem>
                        className="search-template-basic-form"
                        formRef={templateFormRef}
                        layout="horizontal"
                        onFinish={async () => {
                        }}
                        initialValues={{
                            templateName: '',
                            useScope: 1,
                        }}
                        submitter={false}
                    >
                        <ProForm.Group>
                            <ProFormText
                                width={260}
                                name="templateName"
                                label="模板名称"
                                placeholder="请输入模板名称"
                                rules={[
                                    { required: true, message: '请输入模板名称！' },
                                ]}
                            />
                            <ProFormRadio.Group
                                label="使用范围"
                                name="useScope"
                                options={[
                                    {
                                        label: '全院',
                                        value: 0,
                                    },
                                    {
                                        label: '个人',
                                        value: 1,
                                    },
                                ]}
                            />
                        </ProForm.Group>
                    </ProForm>
                </div>

                <SearchConfigEditor
                    value={searchConfig}
                    onChange={setSearchConfig}
                    fields={saveTransferData
                        .filter((item: any) => item.tableCode === 'ms_visit_record' && item.fieldCode)
                        .map((item: any) => ({
                            fieldCode: item.fieldCode,
                            fieldName: item.fieldName,
                        }))}
                />

                <div className="search-template-workspace">
                    <Transfer
                    className="search-template-transfer"
                    dataSource={transferData}
                    targetKeys={targetKeys}
                    render={item => item.title!}
                    showSelectAll={false}
                    onChange={onChange}
                    selectAllLabels={[
                        <span>{targetKeys.length}/{saveTransferData.length}</span>,
                        <span>{alreadyTableData.length}</span>,
                    ]}
                    titles={[
                        <span className="transfer-title">
                            可选字段 <span className="transfer-count">{saveTransferData.length}</span>
                        </span>,
                        <span className="transfer-title">
                            检索条件 <span className="transfer-count">{alreadyTableData.length}</span>
                        </span>,
                    ]}
                    oneWay
                >
                    {
                        ({ direction, selectedKeys, onItemSelectAll }) => {
                            if (direction === 'left') {
                                const checkedKeys = [...selectedKeys, ...targetKeys]

                                return (
                                    <div className="field-picker">
                                        <div className="field-picker-toolbar">
                                            <Select
                                                className="field-picker-category"
                                                allowClear
                                                showSearch
                                                placeholder="分类"
                                                value={classifyId || undefined}
                                                options={pageClassifyData}
                                                onChange={handleClassifyChange}
                                            />
                                            <Radio.Group
                                                value={searchType}
                                                optionType="button"
                                                buttonStyle="solid"
                                                onChange={(event) => handleSearchTypeChange(event.target.value)}
                                            >
                                                <Radio.Button value={2}>关键词</Radio.Button>
                                                <Radio.Button value={1}>数据集</Radio.Button>
                                            </Radio.Group>
                                        </div>
                                        <Search
                                            allowClear
                                            value={searchName}
                                            className="field-picker-search"
                                            placeholder="搜索字段"
                                            onSearch={handleSearch}
                                            onChange={searchValChange}
                                        />
                                        <div className="field-picker-tree">
                                            <Tree
                                                checkable
                                                blockNode
                                                defaultExpandAll
                                                checkedKeys={checkedKeys}
                                                treeData={generateTree(treeData, targetKeys)}
                                                onCheck={(_, { node: { checked } }) => {
                                                    const isCheck = !checked
                                                    const keys = _ as string[]

                                                    const diffKeys = isCheck
                                                        ? difference(keys, selectedKeys)
                                                        : difference(selectedKeys, keys)

                                                    onItemSelectAll(diffKeys as string[], isCheck)
                                                }}
                                            />
                                        </div>
                                    </div>
                                )
                            }
                            if (direction === 'right' && alreadyTableData.length > 0) {
                                return (
                                    <TemplateETable
                                        ref={childRef}
                                        eTableData={alreadyTableData}
                                        handleChange={handleChange}
                                        scrollY={280}
                                    />
                                )
                            }
                        }
                    }
                    </Transfer>
                </div>

                    {previewData && (
                        <div className="etable-preview-footer break-word">
                            <span className="etable-preview-label">条件预览</span>
                            <span>{previewData}</span>
                        </div>
                    )}
                </div>

            </div>
        </Spin>
    )
})

export default IU;