import axios from 'axios';

const COGNITO_REGION = import.meta.env.VITE_COGNITO_REGION || 'ap-south-1';
const USER_POOL_CLIENT_ID = import.meta.env.VITE_COGNITO_CLIENT_ID || 'REPLACE_WITH_CLIENT_ID';

const cognitoUrl = `https://cognito-idp.${COGNITO_REGION}.amazonaws.com/`;

interface CognitoTokens {
  IdToken: string;
  AccessToken: string;
  RefreshToken: string;
  ExpiresIn: number;
}

export interface AuthResult {
  success: boolean;
  tokens?: CognitoTokens;
  error?: string;
  challengeName?: string;
  session?: string;
}

// Direct Cognito InitiateAuth (USER_PASSWORD_AUTH flow)
export async function cognitoSignIn(email: string, password: string): Promise<AuthResult> {
  try {
    const response = await axios.post(cognitoUrl, {
      AuthFlow: 'USER_PASSWORD_AUTH',
      ClientId: USER_POOL_CLIENT_ID,
      AuthParameters: {
        USERNAME: email,
        PASSWORD: password,
      },
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.InitiateAuth',
      },
    });

    if (response.data.AuthenticationResult) {
      return {
        success: true,
        tokens: response.data.AuthenticationResult,
      };
    }

    // Handle NEW_PASSWORD_REQUIRED challenge
    if (response.data.ChallengeName === 'NEW_PASSWORD_REQUIRED') {
      return {
        success: false,
        challengeName: 'NEW_PASSWORD_REQUIRED',
        session: response.data.Session,
        error: 'Password change required',
      };
    }

    return { success: false, error: 'Unexpected response' };
  } catch (error: any) {
    const message = error.response?.data?.message || error.message || 'Authentication failed';
    return { success: false, error: message };
  }
}

// Respond to NEW_PASSWORD_REQUIRED challenge
export async function cognitoNewPassword(session: string, email: string, newPassword: string): Promise<AuthResult> {
  try {
    const response = await axios.post(cognitoUrl, {
      ChallengeName: 'NEW_PASSWORD_REQUIRED',
      ClientId: USER_POOL_CLIENT_ID,
      ChallengeResponses: {
        USERNAME: email,
        NEW_PASSWORD: newPassword,
      },
      Session: session,
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.RespondToAuthChallenge',
      },
    });

    if (response.data.AuthenticationResult) {
      return {
        success: true,
        tokens: response.data.AuthenticationResult,
      };
    }

    return { success: false, error: 'Challenge response failed' };
  } catch (error: any) {
    return { success: false, error: error.response?.data?.message || 'Failed' };
  }
}

// Refresh token
export async function cognitoRefreshToken(refreshToken: string): Promise<AuthResult> {
  try {
    const response = await axios.post(cognitoUrl, {
      AuthFlow: 'REFRESH_TOKEN_AUTH',
      ClientId: USER_POOL_CLIENT_ID,
      AuthParameters: {
        REFRESH_TOKEN: refreshToken,
      },
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.InitiateAuth',
      },
    });

    if (response.data.AuthenticationResult) {
      return { success: true, tokens: response.data.AuthenticationResult };
    }

    return { success: false, error: 'Token refresh failed' };
  } catch (error: any) {
    return { success: false, error: error.response?.data?.message || 'Refresh failed' };
  }
}

// Decode JWT to get user info (no verification - backend validates)
export function decodeToken(token: string): Record<string, any> | null {
  try {
    const payload = token.split('.')[1];
    return JSON.parse(atob(payload));
  } catch {
    return null;
  }
}

interface SimpleResult {
  success: boolean;
  error?: string;
  errorCode?: string;
}

// Self-service signup (the user pool has AllowAdminCreateUserOnly=false, so this is enabled)
export async function cognitoSignUp(email: string, password: string, name: string): Promise<SimpleResult> {
  try {
    await axios.post(cognitoUrl, {
      ClientId: USER_POOL_CLIENT_ID,
      Username: email,
      Password: password,
      UserAttributes: [
        { Name: 'email', Value: email },
        { Name: 'name', Value: name },
      ],
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.SignUp',
      },
    });
    return { success: true };
  } catch (error: any) {
    return {
      success: false,
      error: error.response?.data?.message || 'Sign up failed',
      errorCode: error.response?.data?.__type,
    };
  }
}

// Confirm the email verification code sent after SignUp
export async function cognitoConfirmSignUp(email: string, code: string): Promise<SimpleResult> {
  try {
    await axios.post(cognitoUrl, {
      ClientId: USER_POOL_CLIENT_ID,
      Username: email,
      ConfirmationCode: code,
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.ConfirmSignUp',
      },
    });
    return { success: true };
  } catch (error: any) {
    return {
      success: false,
      error: error.response?.data?.message || 'Verification failed',
      errorCode: error.response?.data?.__type,
    };
  }
}

export async function cognitoResendConfirmationCode(email: string): Promise<SimpleResult> {
  try {
    await axios.post(cognitoUrl, {
      ClientId: USER_POOL_CLIENT_ID,
      Username: email,
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.ResendConfirmationCode',
      },
    });
    return { success: true };
  } catch (error: any) {
    return {
      success: false,
      error: error.response?.data?.message || 'Could not resend code',
      errorCode: error.response?.data?.__type,
    };
  }
}

// Step 1 of password reset: request a code be emailed to the account
export async function cognitoForgotPassword(email: string): Promise<SimpleResult> {
  try {
    await axios.post(cognitoUrl, {
      ClientId: USER_POOL_CLIENT_ID,
      Username: email,
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.ForgotPassword',
      },
    });
    return { success: true };
  } catch (error: any) {
    return {
      success: false,
      error: error.response?.data?.message || 'Request failed',
      errorCode: error.response?.data?.__type,
    };
  }
}

// Step 2 of password reset: submit the code + new password
export async function cognitoConfirmForgotPassword(email: string, code: string, newPassword: string): Promise<SimpleResult> {
  try {
    await axios.post(cognitoUrl, {
      ClientId: USER_POOL_CLIENT_ID,
      Username: email,
      ConfirmationCode: code,
      Password: newPassword,
    }, {
      headers: {
        'Content-Type': 'application/x-amz-json-1.1',
        'X-Amz-Target': 'AWSCognitoIdentityProviderService.ConfirmForgotPassword',
      },
    });
    return { success: true };
  } catch (error: any) {
    return {
      success: false,
      error: error.response?.data?.message || 'Reset failed',
      errorCode: error.response?.data?.__type,
    };
  }
}