import { Ionicons } from '@expo/vector-icons';
import * as AuthSession from 'expo-auth-session';
import { router } from 'expo-router';
import { useEffect } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { appConfig } from '../config';
import { authDiscovery, makeAuthRedirectUri, saveCodeVerifier } from '../services/auth';
import { useAuthStore } from '../store/auth-store';
import { colors, radius, spacing } from '../theme';

export default function LoginScreen() {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const redirectUri = makeAuthRedirectUri();
  const [request, , promptAsync] = AuthSession.useAuthRequest(
    {
      clientId: appConfig.clientId,
      redirectUri,
      responseType: AuthSession.ResponseType.Code,
      scopes: ['api.read', 'api.write'],
      usePKCE: true,
    },
    authDiscovery
  );

  useEffect(() => {
    if (request?.codeVerifier) {
      saveCodeVerifier(request.codeVerifier);
    }
  }, [request]);

  useEffect(() => {
    if (isAuthenticated) {
      router.replace('/account');
    }
  }, [isAuthenticated]);

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.container}>
        <Pressable accessibilityRole="button" accessibilityLabel="Voltar" onPress={() => router.back()} style={styles.backButton}>
          <Ionicons name="arrow-back" size={22} color={colors.ink} />
        </Pressable>

        <View style={styles.brandMark}><Ionicons name="car-sport" size={30} color="#FFFFFF" /></View>
        <Text style={styles.title}>Entrar no Drivio</Text>
        <Text style={styles.subtitle}>Use sua conta segura para solicitar corridas e acompanhar viagens.</Text>

        <View style={styles.securityCard}>
          <Ionicons name="shield-checkmark-outline" size={21} color={colors.primary} />
          <Text style={styles.securityText}>Autenticação OAuth2 com PKCE. Nenhuma senha é enviada ao aplicativo.</Text>
        </View>

        <Pressable
          accessibilityRole="button"
          disabled={!request}
          onPress={() => promptAsync()}
          style={({ pressed }) => [styles.primaryButton, pressed && styles.primaryButtonPressed, !request && styles.buttonDisabled]}
        >
          {!request ? <ActivityIndicator color="#FFFFFF" /> : <Text style={styles.primaryButtonText}>ENTRAR COM SEGURANÇA</Text>}
        </Pressable>

        <Text style={styles.issuerText}>{appConfig.issuerUrl}</Text>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: colors.background },
  container: { flex: 1, paddingHorizontal: spacing.lg, paddingTop: 18, maxWidth: 480, width: '100%', alignSelf: 'center' },
  backButton: { width: 42, height: 42, borderRadius: 21, backgroundColor: colors.surface, alignItems: 'center', justifyContent: 'center', borderWidth: 1, borderColor: colors.border },
  brandMark: { width: 56, height: 56, borderRadius: 12, backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center', marginTop: 54, marginBottom: 24 },
  title: { color: colors.ink, fontSize: 34, lineHeight: 40, fontWeight: '800', letterSpacing: 0 },
  subtitle: { color: colors.muted, fontSize: 16, lineHeight: 24, marginTop: 10, marginBottom: 24 },
  securityCard: { minHeight: 68, borderRadius: radius.md, borderWidth: 1, borderColor: colors.primarySoft, backgroundColor: '#FFFFFF', padding: 14, flexDirection: 'row', alignItems: 'center', gap: 10 },
  securityText: { flex: 1, color: colors.ink, fontSize: 13, lineHeight: 19, fontWeight: '600' },
  primaryButton: { height: 54, borderRadius: radius.md, backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center', marginTop: 20 },
  primaryButtonPressed: { backgroundColor: colors.primaryPressed },
  buttonDisabled: { opacity: 0.55 },
  primaryButtonText: { color: '#FFFFFF', fontSize: 14, fontWeight: '800' },
  issuerText: { color: colors.muted, fontSize: 11, textAlign: 'center', marginTop: 14 },
});
