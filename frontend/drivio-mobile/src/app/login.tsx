import { Ionicons } from "@expo/vector-icons";
import * as AuthSession from "expo-auth-session";
import { router } from "expo-router";
import { useEffect } from "react";
import { StyleSheet, Text, View } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { appConfig } from "../config";
import { BrandMark } from "../components/BrandMark";
import { IconButton } from "../components/IconButton";
import { PrimaryButton } from "../components/PrimaryButton";
import { SecurityNotice } from "../components/SecurityNotice";
import {
  authDiscovery,
  makeAuthRedirectUri,
  saveCodeVerifier,
} from "../services/auth";
import { useAuthStore } from "../store/auth-store";
import { colors, spacing } from "../theme";

export default function LoginScreen() {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const redirectUri = makeAuthRedirectUri();
  const [request, , promptAsync] = AuthSession.useAuthRequest(
    {
      clientId: appConfig.clientId,
      redirectUri,
      responseType: AuthSession.ResponseType.Code,
      scopes: ["api.read", "api.write"],
      usePKCE: true,
    },
    authDiscovery,
  );

  useEffect(() => {
    if (request?.codeVerifier) {
      saveCodeVerifier(request.codeVerifier);
    }
  }, [request]);

  useEffect(() => {
    if (isAuthenticated) {
      router.replace("/account");
    }
  }, [isAuthenticated]);

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.container}>
        <IconButton accessibilityLabel="Voltar" onPress={() => router.back()}>
          <Ionicons name="arrow-back" size={22} color={colors.ink} />
        </IconButton>

        <View style={styles.brandContainer}>
          <BrandMark size={56} />
        </View>
        <Text style={styles.title}>Entrar no Drivio</Text>
        <Text style={styles.subtitle}>
          Use sua conta segura para solicitar corridas e acompanhar viagens.
        </Text>

        <SecurityNotice text="Autenticação OAuth2 com PKCE. Nenhuma senha é enviada ao aplicativo." />

        <PrimaryButton
          label="ENTRAR COM SEGURANÇA"
          onPress={() => promptAsync()}
          disabled={!request}
          loading={!request}
        />
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: colors.background },
  container: {
    flex: 1,
    paddingHorizontal: spacing.lg,
    paddingTop: 18,
    maxWidth: 480,
    width: "100%",
    alignSelf: "center",
  },
  brandContainer: { marginTop: 54, marginBottom: 24 },
  title: {
    color: colors.ink,
    fontSize: 34,
    lineHeight: 40,
    fontWeight: "800",
    letterSpacing: 0,
  },
  subtitle: {
    color: colors.muted,
    fontSize: 16,
    lineHeight: 24,
    marginTop: 10,
    marginBottom: 24,
  },
});
