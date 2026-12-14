import * as AuthSession from "expo-auth-session";
import * as SecureStore from "expo-secure-store";
import { Platform } from "react-native";
import { appConfig } from "../config";

const CODE_VERIFIER_KEY = "drivio.pkce-verifier";

export const authDiscovery = {
  authorizationEndpoint: `${appConfig.issuerUrl}/oauth2/authorize`,
  tokenEndpoint: `${appConfig.issuerUrl}/oauth2/token`,
};

export function makeAuthRedirectUri() {
  if (Platform.OS === "web") {
    return "http://localhost:8081/auth/callback";
  }

  return AuthSession.makeRedirectUri({
    scheme: "drivio",
    path: "auth/callback",
  });
}

export async function saveCodeVerifier(codeVerifier: string) {
  if (Platform.OS === "web") {
    globalThis.sessionStorage?.setItem(CODE_VERIFIER_KEY, codeVerifier);
    return;
  }
  await SecureStore.setItemAsync(CODE_VERIFIER_KEY, codeVerifier);
}

export async function takeCodeVerifier() {
  if (Platform.OS === "web") {
    const codeVerifier =
      globalThis.sessionStorage?.getItem(CODE_VERIFIER_KEY) ?? null;
    globalThis.sessionStorage?.removeItem(CODE_VERIFIER_KEY);
    return codeVerifier;
  }
  const codeVerifier = await SecureStore.getItemAsync(CODE_VERIFIER_KEY);
  if (codeVerifier) await SecureStore.deleteItemAsync(CODE_VERIFIER_KEY);
  return codeVerifier;
}

export async function exchangeAuthorizationCode(
  code: string,
  redirectUri: string,
  codeVerifier?: string,
) {
  return AuthSession.exchangeCodeAsync(
    {
      clientId: appConfig.clientId,
      code,
      redirectUri,
      extraParams: codeVerifier ? { code_verifier: codeVerifier } : undefined,
    },
    authDiscovery,
  );
}
