import apiClient from './apiClient';
import { LoginError, toLoginError } from './loginErrors';
import { MfaChallenge, ResendResult } from './loginService';

/** 對應後端 ForgotPasswordController（/api/auth/forgot-password） */

interface ResetTicketApiResponse {
  resetToken: string;
  username: string;
  /** 重設憑證有效秒數 */
  expiresIn: number;
}

export type ForgotStartResult = ResendResult;

export type ForgotVerifyResult =
  | { status: 'verified'; resetToken: string; username: string; expiresIn: number }
  | { status: 'error'; error: LoginError };

export type ResetPasswordResult = { status: 'done' } | { status: 'error'; error: LoginError };

/** 第一步：帳號＋圖形驗證碼，通過後後端發送 OTP */
export const startForgotPassword = async (
  username: string,
  captchaId: string,
  captchaCode: string
): Promise<ForgotStartResult> => {
  try {
    const { data } = await apiClient.post<MfaChallenge>('/api/auth/forgot-password', {
      username,
      captchaId,
      captchaCode
    });
    return { status: 'sent', challenge: data };
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};

/** 第二步：驗證 OTP，通過後取得重設憑證 */
export const verifyForgotPasswordOtp = async (mfaToken: string, otpCode: string): Promise<ForgotVerifyResult> => {
  try {
    const { data } = await apiClient.post<ResetTicketApiResponse>('/api/auth/forgot-password/otp/verify', {
      mfaToken,
      otpCode
    });
    return { status: 'verified', resetToken: data.resetToken, username: data.username, expiresIn: data.expiresIn };
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};

export const resendForgotPasswordOtp = async (mfaToken: string): Promise<ResendResult> => {
  try {
    const { data } = await apiClient.post<MfaChallenge>('/api/auth/forgot-password/otp/resend', { mfaToken });
    return { status: 'sent', challenge: data };
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};

/** 第三步：設定新密碼並解鎖帳號 */
export const resetPassword = async (
  resetToken: string,
  newPassword: string,
  confirmPassword: string
): Promise<ResetPasswordResult> => {
  try {
    await apiClient.post('/api/auth/forgot-password/reset', { resetToken, newPassword, confirmPassword });
    return { status: 'done' };
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};
