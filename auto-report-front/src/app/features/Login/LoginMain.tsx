import { ConfigProvider, Form } from 'antd';
import { notifyError } from 'app/common/utils/notify';
import React, { useCallback, useState } from 'react';
import { useDispatch } from 'react-redux';
import { useHistory } from 'react-router-dom';
import { loginSuccess } from 'app/store/auth/actions';
import { fetchConfigRequest } from 'app/store/config/actions';
import LoginForm from './LoginForm';
import OtpForm from './OtpForm';
import ForgotPasswordFlow from './ForgotPassword';
import { useLoginCaptcha } from './useLoginCaptcha';
import { Path } from 'app/core/router/paths';
import { login, LoginError, MfaChallenge, resendOtp, verifyOtp } from 'app/core/services/loginService';
import LoadingSpinner from 'app/common/components/Spinner/LoadingSpinner';

import homeImg from 'assets/img/pic/Home.jpg';
import userIcon from 'assets/img/pic/icon_friends-green.png';
import loginLogo from 'assets/img/icons/my-logo.png';

import * as Yup from 'yup';
import { LoginFormValues } from './types';
import { useYupValidator } from 'app/core/hooks/useYupValidator';
import { debounce } from 'lodash';

const schema = Yup.object({
  memberId: Yup.string().required('請輸入帳號'),
  passPhrase: Yup.string().required('請輸入密碼'),
  captchaCode: Yup.string().required('請輸入驗證碼')
});

const fieldValidateStrategy = {
  memberId: { onChange: true, onBlur: true },
  passPhrase: { onChange: true, onBlur: true },
  captchaCode: { onChange: true, onBlur: false }
};

const globalTheme = {
  token: {
    colorPrimary: '#348d8f',
    controlHeight: 50,
    borderRadius: 8,
    colorBgTextHover: '#cde3e3',
    fontFamily: '"Helvetica Neue", Helvetica, Arial, sans-serif',
    fontSize: 19.2
  },
  components: {
    Button: {
      colorPrimary: '#348d8f',
      defaultColor: '#348d8f',
      defaultBorderColor: '#348d8f',
      defaultBg: '#ffffff',
      defaultHoverColor: '#348d8f',
      defaultHoverBorderColor: '#348d8f',
      defaultHoverBg: '#cde3e3',
      defaultActiveColor: '#348d8f',
      defaultActiveBorderColor: '#348d8f',
      defaultActiveBg: '#2c787a',
      controlHeight: 50,
      borderRadius: 8
    },
    Input: {
      controlHeight: 50
    },
    Select: {
      controlHeight: 50
    }
  }
};


const LoginMain: React.FC = () => {
  const [form] = Form.useForm<LoginFormValues>();
  const { validateField, validateForm } = useYupValidator(schema);
  const [errors, setErrors] = useState<Partial<Record<keyof LoginFormValues, string>>>({});
  const [submitting, setSubmitting] = useState(false);
  const history = useHistory();
  const dispatch = useDispatch();

  const { captchaImg, captchaId, captchaLoading, fetchCaptcha } = useLoginCaptcha();

  /** 有值代表帳密已通過，進入第二步 OTP 驗證 */
  const [challenge, setChallenge] = useState<MfaChallenge | null>(null);
  const [pendingUsername, setPendingUsername] = useState('');
  const [otpBusy, setOtpBusy] = useState(false);

  /** 有值代表在忘記密碼流程，值為目前步驟的標題 */
  const [forgotTitle, setForgotTitle] = useState<string | null>(null);
  const [forgotBusy, setForgotBusy] = useState(false);

  const completeLogin = useCallback(
    (username: string, token: string) => {
      dispatch(loginSuccess(username, token));
      dispatch(fetchConfigRequest());
      history.push(Path.EXCEPTION_EVENT);
    },
    [dispatch, history]
  );

  /** 回到帳密步驟（使用者按返回，或 MFA 流程失效） */
  const restartLogin = useCallback(
    (message?: string) => {
      setChallenge(null);
      setPendingUsername('');
      setErrors({});
      fetchCaptcha();
      if (message) {
        notifyError(message);
      }
    },
    [fetchCaptcha]
  );

  const handleOtpVerify = useCallback(
    async (mfaToken: string, otpCode: string): Promise<LoginError | null> => {
      const result = await verifyOtp(mfaToken, otpCode, pendingUsername);
      if (result.status === 'authenticated') {
        completeLogin(pendingUsername, result.token);
        return null;
      }
      return result.status === 'error' ? result.error : null;
    },
    [pendingUsername, completeLogin]
  );

  const openForgotPassword = () => {
    form.setFieldsValue({ captchaCode: '' });
    setErrors({});
    setForgotTitle('忘記密碼');
  };

  /** 從忘記密碼回到登入：換一張圖形驗證碼 */
  const closeForgotPassword = useCallback(() => {
    setForgotTitle(null);
    setForgotBusy(false);
    fetchCaptcha();
  }, [fetchCaptcha]);

  const handleFinish = async (values: LoginFormValues) => {
    const { isValid, errors: formErrors } = await validateForm(values);

    if (!isValid) {
      setErrors(formErrors);
      return;
    }

    const { memberId, passPhrase, captchaCode } = values;
    setSubmitting(true);
    try {
      const result = await login(memberId, passPhrase, captchaId, captchaCode);

      if (result.status === 'authenticated') {
        completeLogin(memberId, result.token);
        return;
      }
      if (result.status === 'mfa') {
        // 圖形驗證碼已使用，先清空（LoginForm 還掛載時處理），返回時才不會帶到舊值
        form.setFieldsValue({ captchaCode: '' });
        setPendingUsername(memberId);
        setChallenge(result.challenge);
        return;
      }

      // 圖形驗證碼用過即失效，失敗後一律換一張
      fetchCaptcha();
      if (result.error.kind === 'captcha') {
        setErrors((prev) => ({ ...prev, captchaCode: result.error.message }));
      } else {
        notifyError(result.error.message);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const validateFieldDebouncedFn = async (
    field: keyof LoginFormValues,
    value: any
  ) => {
    const error = await validateField(field, value);
    setErrors((prev) => ({ ...prev, [field]: error }));
  };

  const debouncedValidateField = debounce(validateFieldDebouncedFn, 500);

  const handleValuesChange = async (changed: Partial<LoginFormValues>, all: LoginFormValues) => {
    const [field, value] = Object.entries(changed)[0] as [
      keyof LoginFormValues,
      LoginFormValues[keyof LoginFormValues]
    ];

    if (fieldValidateStrategy[field]?.onChange) {
      debouncedValidateField(field, value);
    }
  };

  return (
    <ConfigProvider theme={globalTheme}>
      <LoadingSpinner visible={submitting || otpBusy || forgotBusy} />
      <div className="login-page">
        {}
        <header className="login-page-header">
          <div className="login-page-header-inner">
            <div className="login-page-header-brand">
              <img src={loginLogo} alt="logo-台銀人壽" className="login-page-logo" />
              <div className="login-page-header-title">自監控系統</div>
            </div>
          </div>
        </header>

        {}
        <div className="login-page-content">
          <div className="login-page-container">
            {}
            <div className="login-page-hero login-hero-lg">
              <img src={homeImg} alt="home" className="login-page-hero-img" />
            </div>

            {}
            <div className="login-page-form-col">
              <div className="login-form-wrapper nc-bg-tertiary">
                <div className="login-page-form-title-block">
                  <h4 className="login-page-form-title nc-text-green-300">
                    {forgotTitle ?? (challenge ? '雙因子驗證' : '使用者登入')}
                  </h4>
                  <img src={userIcon} alt="user-icon" className="login-page-form-icon" />
                </div>
                <div className="login-page-form-scroll">
                  {forgotTitle !== null ? (
                    <ForgotPasswordFlow
                      onExit={closeForgotPassword}
                      onStepChange={setForgotTitle}
                      onBusyChange={setForgotBusy}
                    />
                  ) : challenge ? (
                    <OtpForm
                      challenge={challenge}
                      onVerify={handleOtpVerify}
                      onResend={resendOtp}
                      onRestart={restartLogin}
                      onSubmittingChange={setOtpBusy}
                    />
                  ) : (
                    <LoginForm
                      form={form}
                      errors={errors}
                      captchaImg={captchaImg}
                      captchaLoading={captchaLoading}
                      submitting={submitting}
                      onRefreshCaptcha={fetchCaptcha}
                      onFinish={handleFinish}
                      onValuesChange={handleValuesChange}
                      onForgotPassword={openForgotPassword}
                    />
                  )}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </ConfigProvider>
  );
};

export default LoginMain;