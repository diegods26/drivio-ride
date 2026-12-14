import { router, useLocalSearchParams } from "expo-router";
import { useEffect, useRef, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  View,
} from "react-native";
import {
  exchangeAuthorizationCode,
  makeAuthRedirectUri,
  takeCodeVerifier,
} from "../../services/auth";
import { useAuthStore } from "../../store/auth-store";
import { colors, radius, spacing } from "../../theme";

export default function AuthCallbackScreen() {
  const params = useLocalSearchParams<{ code?: string; error?: string }>();
  const setSession = useAuthStore((state) => state.setSession);
  const [error, setError] = useState<string | null>(null);
  const exchanging = useRef(false);

  useEffect(() => {
    if (exchanging.current) return;

    async function exchange() {
      exchanging.current = true;
      if (params.error) {
        setError("A autorizacao foi cancelada ou recusada.");
        return;
      }
      if (!params.code) {
        setError("Nao recebemos o codigo de autorizacao.");
        return;
      }

      try {
        const codeVerifier = await takeCodeVerifier();
        const token = await exchangeAuthorizationCode(
          String(params.code),
          makeAuthRedirectUri(),
          codeVerifier ?? undefined,
        );
        await setSession(token.accessToken, token.expiresIn);
        router.replace("/account");
      } catch {
        setError("Nao foi possivel concluir a autenticacao. Tente novamente.");
      }
    }

    exchange();
  }, [params.code, params.error, setSession]);

  return (
    <View style={styles.container}>
      {!error ? (
        <>
          <ActivityIndicator size="large" color={colors.primary} />
          <Text style={styles.title}>Concluindo entrada...</Text>
        </>
      ) : (
        <>
          <Text style={styles.title}>Nao foi possivel entrar</Text>
          <Text style={styles.message}>{error}</Text>
          <Pressable
            accessibilityRole="button"
            onPress={() => router.replace("/login")}
            style={styles.button}
          >
            <Text style={styles.buttonText}>TENTAR NOVAMENTE</Text>
          </Pressable>
        </>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
    alignItems: "center",
    justifyContent: "center",
    paddingHorizontal: spacing.lg,
  },
  title: {
    color: colors.ink,
    fontSize: 22,
    fontWeight: "800",
    marginTop: 16,
    textAlign: "center",
  },
  message: {
    color: colors.muted,
    fontSize: 15,
    lineHeight: 22,
    marginTop: 8,
    textAlign: "center",
  },
  button: {
    height: 52,
    borderRadius: radius.md,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
    marginTop: 20,
    paddingHorizontal: 22,
  },
  buttonText: { color: "#FFFFFF", fontSize: 14, fontWeight: "800" },
});
