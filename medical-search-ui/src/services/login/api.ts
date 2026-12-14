// @ts-ignore
/* eslint-disable */
import { request } from '@umijs/max';

/** 获取当前的用户 GET /api/currentUser */
export async function currentUser(options?: { [key: string]: any }) {
  return request<{
    data: LOGINAPI.CurrentUser;
  }>('/medical-search-admin/sys/user/info', {
    method: 'GET',
    ...(options || {}),
  });
}

/** 退出登录接口 POST /api/login/outLogin */
export async function outLogin(options?: { [key: string]: any }) {
  return request<Record<string, any>>('/medical-search-admin/logout', {
    method: 'POST',
    ...(options || {}),
  });
}

/** 单点登录 token 验证 POST /medical-search-admin/sso */
export async function checkToken(body: URLSearchParams, options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/sso', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      data: body,
      ...(options || {}),
    });
  }

/** 业务系统 SSO 登录参数；loginId 与本系统 sys_user.login_id 对应。 */
export interface SsoLoginParams {
  loginId: string;
  timestamp: number;
  nonce: string;
  targetSystem: string;
  signature: string;
}

/** 业务系统 SSO 登录 POST /medical-search-admin/sso/login */
export async function ssoLoginByLoginId(body: SsoLoginParams, options?: { [key: string]: any }) {
  return request<API.RequestResult>('/medical-search-admin/sso/login', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  });
}

/** 登录接口 POST /api/login/account */
export async function login(body: LOGINAPI.LoginParams, options?: { [key: string]: any }) {
  return request<API.RequestResult>('/medical-search-admin/login', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  });
}

/** 此处后端没有提供注释 GET /api/notices */
export async function getNotices(options?: { [key: string]: any }) {
  return request<LOGINAPI.NoticeIconList>('/api/notices', {
    method: 'GET',
    ...(options || {}),
  });
}

/** 获取规则列表 GET /api/rule */
export async function rule(
  params: {
    // query
    /** 当前的页码 */
    current?: number;
    /** 页面的容量 */
    pageSize?: number;
  },
  options?: { [key: string]: any },
) {
  return request<LOGINAPI.RuleList>('/api/rule', {
    method: 'GET',
    params: {
      ...params,
    },
    ...(options || {}),
  });
}

/** 新建规则 PUT /api/rule */
export async function updateRule(options?: { [key: string]: any }) {
  return request<LOGINAPI.RuleListItem>('/api/rule', {
    method: 'PUT',
    ...(options || {}),
  });
}

/** 新建规则 POST /api/rule */
export async function addRule(options?: { [key: string]: any }) {
  return request<LOGINAPI.RuleListItem>('/api/rule', {
    method: 'POST',
    ...(options || {}),
  });
}

/** 删除规则 DELETE /api/rule */
export async function removeRule(options?: { [key: string]: any }) {
  return request<Record<string, any>>('/api/rule', {
    method: 'DELETE',
    ...(options || {}),
  });
}


export async function getLoginBranding(options?: { [key: string]: any }) {
  return request<{
    code: number;
    data?: { hospitalName?: string; logoBase64?: string };
    msg?: string;
  }>('/medical-search-admin/login/branding', {
    method: 'GET',
    ...(options || {}),
  });
}
