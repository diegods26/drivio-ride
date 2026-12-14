import Constants from 'expo-constants';
import { Platform } from 'react-native';

const configuredApiUrl = process.env.EXPO_PUBLIC_API_URL;

function defaultApiUrl() {
  if (configuredApiUrl) return configuredApiUrl;
  if (Platform.OS === 'android') return 'http://10.0.2.2:8080';
  return 'http://localhost:8080';
}

export const appConfig = {
  apiUrl: defaultApiUrl().replace(/\/$/, ''),
  issuerUrl: (process.env.EXPO_PUBLIC_AUTH_ISSUER ?? 'http://localhost:8080').replace(/\/$/, ''),
  clientId: process.env.EXPO_PUBLIC_OAUTH_CLIENT_ID ?? 'drivio-web',
  appVersion: Constants.expoConfig?.version ?? '1.0.0',
};
