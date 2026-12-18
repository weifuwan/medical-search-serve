import { getHispitalInfo } from '@/services/systemSet/api';
import { clearActiveSearchTemplate } from '@/services/searchTemplate/searchConfig';
import { setSessionVal } from '@/utils';
import { history, useDispatch, useModel } from '@umijs/max';
import { message, Spin } from 'antd';
import React, { useEffect } from 'react';
import { flushSync } from 'react-dom';

const TransitionPage: React.FC = () => {
    const { initialState, setInitialState } = useModel('@@initialState')
    const dispatch = useDispatch()

    const fetchUserInfo = async () => {
        const expression = new URLSearchParams(history.location.search).get('expression') ?? ''
        const userInfo = await initialState?.fetchUserInfo?.()
        const permissionList = await initialState?.fetchPermission?.()
        if (expression.trim() && (!userInfo || !Array.isArray(permissionList))) {
            history.replace('/user/login')
            return
        }
        if (userInfo && permissionList) {
            flushSync(() => {
                setInitialState((s) => ({
                    ...s,
                    currentUser: userInfo,
                    permissionList: permissionList,
                    hasRoutes: permissionList.map((item: any) => item.name)
                }))
            })
        }

        // 获取医院信息
        const { code, data } = await getHispitalInfo()
        if (code === 0) {
            // setLocalVal('logoUrl', data.filter((item: { paramCode: string }) => item.paramCode === 'HOSPITAL_LOGO_URL')[0].paramValue)
            // setSessionVal('hispitalName', data.filter((item: { paramCode: string }) => item.paramCode === 'HOSPITAL_NAME')[0].paramValue)
        }

        const returnTo = sessionStorage.getItem('expressionShareReturnTo')
        sessionStorage.removeItem('expressionShareReturnTo')

        if (expression.trim()) {
            // 检索页依赖已初始化的用户信息及首页访问权限。
            if (permissionList?.some((item: any) => item.name === '首页')) {
                clearActiveSearchTemplate()
                dispatch({ type: 'searchModel/reset' })
                setSessionVal('dimensionVal', 0)
                setSessionVal('searchVal', expression)
                history.replace({
                    pathname: '/home/searchList',
                    search: `?searchParams=${encodeURIComponent(expression)}`,
                })
                return
            }
            message.warning('当前用户没有检索权限')
        }

        const url = returnTo?.startsWith('/share/') ? returnTo :
            permissionList?.length ? permissionList[0].url : '/help'
        history.push(url)
    }

    useEffect(() => {
        fetchUserInfo()
    },[])

    return (
        <div style={{ width: "100%", height: "100%", display: 'grid', placeItems: 'center' }}>
            <Spin size="large" />
        </div>
    );
}

export default TransitionPage;
