import { checkToken, getLoginBranding, login, ssoLoginByLoginId } from '@/services/login/api';
import { getLocalVal, getToken, setLocalVal, setSessionVal, setToken } from '@/utils';
import {
  EyeInvisibleOutlined,
  EyeOutlined,
  LockOutlined,
  SafetyCertificateOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { history } from '@umijs/max';
import { message } from 'antd';
import React, { useEffect, useState } from 'react';
import styles from './index.less';

const jumpPath = '/transition/index';
const defaultHospitalName = '佳缘科技股份有限公司';

const MedicalIcon: React.FC = () => (
  <svg viewBox="0 0 64 64" aria-hidden="true" className={styles.medicalIcon}>
    <rect x="23" y="2" width="18" height="60" rx="9" fill="#079d86" />
    <rect x="2" y="23" width="60" height="18" rx="9" fill="#079d86" />
    <rect x="28" y="13" width="8" height="38" rx="3" fill="#fff" />
    <rect x="13" y="28" width="38" height="8" rx="3" fill="#fff" />
  </svg>
);

const Login: React.FC = () => {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [autoLogin, setAutoLogin] = useState(() => Boolean(getLocalVal('autoLogin')));
  const [passwordVisible, setPasswordVisible] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [loginError, setLoginError] = useState('');
  const [hospitalName, setHospitalName] = useState(defaultHospitalName);
  const [hospitalLogo, setHospitalLogo] = useState('');

  useEffect(() => {
    let mounted = true;

    getLoginBranding({ skipErrorHandler: true })
      .then(({ code, data }) => {
        if (!mounted || code !== 0 || !data) return;
        if (data.hospitalName?.trim()) setHospitalName(data.hospitalName.trim());
        if (data.logoBase64?.startsWith('data:image/')) setHospitalLogo(data.logoBase64);
      })
      .catch(() => {
        // The login form remains available when branding cannot be loaded.
      });

    const loginFromSso = async () => {
      setSessionVal('isOverdue', false);

      // 保留统一门户 singleToken 登录；没有 singleToken 时再检查 RDR 的签名登录参数。
      const singleToken = new URLSearchParams(window.location.search).get('singleToken');
      if (singleToken) {
        try {
          const params = new URLSearchParams();
          params.append('singleToken', singleToken);
          const { code, data } = await checkToken(params);
          if (code === 0 && data?.token) {
            setSessionVal('searchVal', '');
            setToken(data.token);
            setLocalVal('autoLogin', false);
            history.push(jumpPath);
            return;
          }
        } catch {
          // 统一使用提示，不向页面暴露门户令牌校验细节。
        }
        setLoginError('单点登录失败，请从统一门户重新进入');
        return;
      }

      const url = new URL(window.location.href);
      const hashQueryIndex = url.hash.indexOf('?');
      const hashParams = new URLSearchParams(
        hashQueryIndex >= 0 ? url.hash.slice(hashQueryIndex + 1) : '',
      );
      const keys = ['loginId', 'timestamp', 'signature'];
      const hasSignedParams = keys.some((key) => hashParams.has(key) || url.searchParams.has(key));

      if (hasSignedParams) {
        const readParam = (key: string) => hashParams.get(key) ?? url.searchParams.get(key);
        const loginId = readParam('loginId')?.trim() ?? '';
        const timestampText = readParam('timestamp') ?? '';
        const timestamp = Number(timestampText);
        const signature = readParam('signature') ?? '';
        const expression = readParam('expression') ?? '';

        // 签名参数只用于本次兑换，立即从地址栏移除，避免留在浏览器历史中。
        keys.forEach((key) => {
          hashParams.delete(key);
          url.searchParams.delete(key);
        });
        if (hashQueryIndex >= 0) {
          const route = url.hash.slice(0, hashQueryIndex);
          const remaining = hashParams.toString();
          url.hash = remaining ? `${route}?${remaining}` : route;
        }
        window.history.replaceState(
          window.history.state,
          '',
          `${url.pathname}${url.search}${url.hash}`,
        );

        if (!loginId || !Number.isSafeInteger(timestamp) || timestamp <= 0 || !signature) {
          setLoginError('单点登录参数无效，请从科研数据中心重新进入');
          return;
        }

        try {
          const { code, data, msg } = await ssoLoginByLoginId({
            loginId,
            timestamp,
            signature,
          });
          if (code === 0 && data?.token) {
            setSessionVal('searchVal', '');
            setToken(data.token);
            setLocalVal('autoLogin', false);
            // 先经过权限初始化页面，再携带科研检索表达式跳转。
            if (expression.trim()) {
              history.replace({
                pathname: jumpPath,
                search: `?expression=${encodeURIComponent(expression)}`,
              });
            } else {
              history.push(jumpPath);
            }
            return;
          }
          setLoginError(msg || '单点登录失败，请从科研数据中心重新进入');
        } catch {
          setLoginError('单点登录失败，请从科研数据中心重新进入');
        }
        return;
      }

      if (getLocalVal('autoLogin') && getToken()) {
        history.push(jumpPath);
      }
    };

    void loginFromSso();

    return () => {
      mounted = false;
    };
  }, []);

  const handleSubmit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submitting) return;

    const loginName = username.trim();
    if (!loginName || !password) {
      setLoginError('请输入用户名和密码');
      return;
    }

    setLoginError('');
    setSubmitting(true);
    try {
      const { code, data, msg } = await login({
        username: loginName,
        password,
        autoLogin,
      });
      if (code === 0 && data?.token) {
        setSessionVal('searchVal', '');
        setToken(data.token);
        setLocalVal('autoLogin', autoLogin);
        history.push(jumpPath);
        message.success('登录成功！');
      } else {
        setLoginError(msg || '登录失败，请检查用户名或密码');
      }
    } catch {
      setLoginError('登录失败，请重试');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className={styles.container}>
      <header className={styles.brand} aria-label={hospitalName}>
        <div className={styles.brandIcon}>
          {hospitalLogo ? (
            <img src={hospitalLogo} alt="" className={styles.hospitalLogo} />
          ) : (
            <MedicalIcon />
          )}
        </div>
        <span className={styles.brandDivider} aria-hidden="true" />
        <div className={styles.brandCopy}>
          <div className={styles.hospitalName}>{hospitalName}</div>
          {hospitalName === defaultHospitalName && (
            <div className={styles.hospitalEnglish}></div>
          )}
        </div>
      </header>

      <section className={styles.card} aria-labelledby="login-title">
        <h1 className={styles.title} id="login-title">欢迎登录</h1>
        <span className={styles.titleLine} aria-hidden="true" />
        <p className={styles.description}>请使用您的工作账号登录</p>

        <form className={styles.loginForm} onSubmit={handleSubmit}>
          <div className={styles.field}>
            <UserOutlined className={styles.fieldIcon} aria-hidden="true" />
            <input
              aria-label="用户名"
              autoComplete="username"
              name="username"
              placeholder="用户名"
              type="text"
              value={username}
              onChange={(event) => setUsername(event.target.value)}
            />
          </div>

          <div className={styles.field}>
            <LockOutlined className={styles.fieldIcon} aria-hidden="true" />
            <input
              aria-label="密码"
              autoComplete="current-password"
              name="password"
              placeholder="密码"
              type={passwordVisible ? 'text' : 'password'}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
            <button
              className={styles.visibilityButton}
              type="button"
              aria-label={passwordVisible ? '隐藏密码' : '显示密码'}
              aria-pressed={passwordVisible}
              onClick={() => setPasswordVisible(!passwordVisible)}
            >
              {passwordVisible ? <EyeOutlined /> : <EyeInvisibleOutlined />}
            </button>
          </div>

          <label className={styles.remember}>
            <input
              type="checkbox"
              checked={autoLogin}
              onChange={(event) => setAutoLogin(event.target.checked)}
            />
            <span>自动登录</span>
          </label>

          {loginError && <div className={styles.loginError} role="alert">{loginError}</div>}

          <button className={styles.submitButton} type="submit" disabled={submitting}>
            {submitting ? '登录中…' : '登 录'}
          </button>
        </form>

        <div className={styles.securityNote}>
          <span className={styles.securityLine} />
          <SafetyCertificateOutlined aria-hidden="true" />
          <span>安全访问 · 授权使用</span>
          <span className={styles.securityLine} />
        </div>
      </section>
    </main>
  );
};

export default Login;
