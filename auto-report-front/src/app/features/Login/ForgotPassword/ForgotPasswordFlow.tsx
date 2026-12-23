import React, { useCallback, useEffect, useState } from 'react';
import { Button, Result } from 'antd';
import { notifyError } from 'app/common/utils/notify';
import { LoginError, MfaChallenge } from 'app/core/services/loginService';
import {
  resendForgotPasswordOtp,
  resetPassword,
  startForgotPassword,
  verifyForgotPasswordOtp
} from 'app/core/services/forgotPasswordService';
import OtpForm from '../OtpForm';
import { useLoginCaptcha } from '../useLoginCaptcha';
import ForgotAccountForm, { ForgotAccountValues } from './ForgotAccountForm';
import ResetPasswordForm, { ResetPasswordValues } from './ResetPasswordForm';

/** 忘記密碼的步驟（狀態機）：帳號 → OTP → 新密碼 → 完成 */
type Step =
  | { name: 'account' }
  | { name: 'otp'; challenge: MfaChallenge }
  | { name: 'reset'; resetToken: string; username: string }
  | { name: 'done' };

export const FORGOT_STEP_TITLE: Record<Step['name'], string> = {
  account: '忘記密碼',
  otp: '身分驗證',
  reset: '設定新密碼',
  done: '重設完成'
};

interface ForgotPasswordFlowProps {
  /** 回到登入畫面 */
  onExit: () => void;
  onStepChange?: (title: string) => void;
  onBusyChange?: (busy: boolean) => void;
}

const ForgotPasswordFlow: React.FC<ForgotPasswordFlowProps> = ({ onExit, onStepChange, onBusyChange }) => {
  const [step, setStep] = useState<Step>({ name: 'account' });
  const [submitting, setSubmitting] = useState(false);
  const [otpBusy, setOtpBusy] = useState(false);
  const [captchaError, setCaptchaError] = useState<string>();
  const [passwordError, setPasswordError] = useState<string>();
  const { captchaImg, captchaId, captchaLoading, fetchCaptcha } = useLoginCaptcha();

  useEffect(() => {
    onStepChange?.(FORGOT_STEP_TITLE[step.name]);
  }, [step.name, onStepChange]);

  useEffect(() => {
    onBusyChange?.(submitting || otpBusy);
  }, [submitting, otpBusy, onBusyChange]);

  /** 流程失效（OTP 逾時、重設憑證過期等）：回到第一步 */
  const restart = useCallback(
    (message?: string) => {
      setStep({ name: 'account' });
      setCaptchaError(undefined);
      setPasswordError(undefined);
      fetchCaptcha();
      if (message) {
        notifyError(message);
      }
    },
    [fetchCaptcha]
  );

  const handleAccount = async ({ username, captchaCode }: ForgotAccountValues) => {
    setSubmitting(true);
    setCaptchaError(undefined);
    try {
      const result = await startForgotPassword(username, captchaId, captchaCode);
      if (result.status === 'sent') {
        setStep({ name: 'otp', challenge: result.challenge });
        return;
      }
      // 圖形驗證碼用過即失效，失敗後一律換一張
      fetchCaptcha();
      if (result.error.kind === 'captcha') {
        setCaptchaError(result.error.message);
      } else {
        notifyError(result.error.message);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleVerify = async (mfaToken: string, otpCode: string): Promise<LoginError | null> => {
    const result = await verifyForgotPasswordOtp(mfaToken, otpCode);
    if (result.status === 'verified') {
      setStep({ name: 'reset', resetToken: result.resetToken, username: result.username });
      return null;
    }
    return result.error;
  };

  const handleReset = async ({ newPassword, confirmPassword }: ResetPasswordValues) => {
    if (step.name !== 'reset') return;
    setSubmitting(true);
    setPasswordError(undefined);
    try {
      const result = await resetPassword(step.resetToken, newPassword, confirmPassword);
      if (result.status === 'done') {
        setStep({ name: 'done' });
        return;
      }
      switch (result.error.kind) {
        case 'password':
          setPasswordError(result.error.message);
          break;
        case 'restart':
          restart(result.error.message);
          break;
        default:
          notifyError(result.error.message);
      }
    } finally {
      setSubmitting(false);
    }
  };

  switch (step.name) {
    case 'otp':
      return (
        <OtpForm
          challenge={step.challenge}
          onVerify={handleVerify}
          onResend={resendForgotPasswordOtp}
          onRestart={restart}
          onSubmittingChange={setOtpBusy}
          submitLabel="驗證"
          restartLabel="返回上一步"
        />
      );
    case 'reset':
      return (
        <ResetPasswordForm
          username={step.username}
          submitting={submitting}
          serverError={passwordError}
          onSubmit={handleReset}
          onBack={onExit}
        />
      );
    case 'done':
      return (
        <Result
          status="success"
          title="密碼已重設"
          subTitle="帳號已解鎖，請使用新密碼登入。"
          extra={
            <Button type="primary" size="large" onClick={onExit}>
              返回登入
            </Button>
          }
        />
      );
    default:
      return (
        <ForgotAccountForm
          captchaImg={captchaImg}
          captchaLoading={captchaLoading}
          submitting={submitting}
          captchaError={captchaError}
          onRefreshCaptcha={fetchCaptcha}
          onSubmit={handleAccount}
          onBack={onExit}
        />
      );
  }
};

export default ForgotPasswordFlow;
