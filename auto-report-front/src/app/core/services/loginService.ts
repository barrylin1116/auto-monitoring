import apiClient from './apiClient';
import { LoginError, toLoginError } from './loginErrors';

export type { LoginError, LoginErrorKind } from './loginErrors';

export type OtpChannel = 'sms' | 'mail';

export interface MfaChallenge {
  mfaToken: string;
  channel: OtpChannel;
  /** 遮罩後的手機／Email */
  maskedTarget: string;
  /** 驗證碼有效秒數 */
  otpExpiresIn: number;
  /** 幾秒後可重新發送 */
  resendAfter: number;
}

/** 登入（或 OTP 驗證）的結果 */
export type LoginResult =
  | { status: 'authenticated'; token: string; username: string }
  | { status: 'mfa'; challenge: MfaChallenge }
  | { status: 'error'; error: LoginError };

export type ResendResult =
  | { status: 'sent'; challenge: MfaChallenge }
  | { status: 'error'; error: LoginError };

interface LoginApiResponse {
  mfaRequired: boolean;
  token?: string;
  username?: string;
  expiresIn?: number;
  mfa?: MfaChallenge;
}

interface CaptchaApiResponse {
  captchaId: string;
  captchaBase64: string;
}

export interface CaptchaResult {
  captchaId: string;
  image: string;
}

export const OTP_CHANNEL_LABEL: Record<OtpChannel, string> = {
  sms: '簡訊',
  mail: 'Email'
};

const toLoginResult = (data: LoginApiResponse, fallbackUsername: string): LoginResult => {
  if (data.mfaRequired && data.mfa) {
    return { status: 'mfa', challenge: data.mfa };
  }
  return {
    status: 'authenticated',
    token: data.token || '',
    username: data.username || fallbackUsername
  };
};

export const fetchCaptcha = async (): Promise<CaptchaResult> => {
  const { data } = await apiClient.get<CaptchaApiResponse>('/api/auth/captcha');
  const base64 = data?.captchaBase64 || '';
  return {
    captchaId: data?.captchaId || '',
    image: base64 ? `data:image/png;base64,${base64}` : ''
  };
};

/** 第一步：帳號密碼＋圖形驗證碼 */
export const login = async (
  memberId: string,
  passPhrase: string,
  captchaId: string,
  captchaCode: string
): Promise<LoginResult> => {
  try {
    const { data } = await apiClient.post<LoginApiResponse>('/api/auth/login', {
      username: memberId,
      password: passPhrase,
      captchaId,
      captchaCode
    });
    return toLoginResult(data, memberId);
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};

/** 第二步：驗證 OTP */
export const verifyOtp = async (mfaToken: string, otpCode: string, username: string): Promise<LoginResult> => {
  try {
    const { data } = await apiClient.post<LoginApiResponse>('/api/auth/otp/verify', { mfaToken, otpCode });
    return toLoginResult(data, username);
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};

export const resendOtp = async (mfaToken: string): Promise<ResendResult> => {
  try {
    const { data } = await apiClient.post<MfaChallenge>('/api/auth/otp/resend', { mfaToken });
    return { status: 'sent', challenge: data };
  } catch (error) {
    return { status: 'error', error: toLoginError(error) };
  }
};
