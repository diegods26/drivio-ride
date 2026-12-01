import { useQuery } from '@tanstack/react-query';
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { appConfig } from '../config';
import { fetchHealth } from '../services/api';
import { colors } from '../theme';

export default function WelcomeScreen() {
  const health = useQuery({
    queryKey: ['health'],
    queryFn: fetchHealth,
  });

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.container}>
        <View style={styles.brandMark}><Text style={styles.brandMarkText}>D</Text></View>
        <Text style={styles.eyebrow}>DRIVIO MOBILE</Text>
        <Text style={styles.title}>Sua corrida começa aqui.</Text>
        <Text style={styles.subtitle}>
          Conecte-se ao backend para solicitar corridas, acompanhar motoristas e gerenciar sua conta.
        </Text>

        <View style={styles.statusCard}>
          <View>
            <Text style={styles.statusLabel}>Backend</Text>
            <Text style={styles.statusUrl} numberOfLines={1}>{appConfig.apiUrl}</Text>
          </View>
          {health.isPending ? (
            <ActivityIndicator color={colors.primary} />
          ) : (
            <View style={[
              styles.statusBadge,
              health.isSuccess && health.data.status === 'UP'
                ? styles.statusSuccess
                : styles.statusDanger,
            ]}>
              <Text style={styles.statusBadgeText}>
                {health.isSuccess && health.data.status === 'UP' ? 'ONLINE' : 'OFFLINE'}
              </Text>
            </View>
          )}
        </View>

        <Pressable
          accessibilityRole="button"
          disabled={!health.isSuccess || health.data.status !== 'UP'}
          onPress={() => health.refetch()}
          style={({ pressed }) => [
            styles.primaryButton,
            pressed && styles.primaryButtonPressed,
            (!health.isSuccess || health.data.status !== 'UP') && styles.buttonDisabled,
          ]}
        >
          <Text style={styles.primaryButtonText}>VERIFICAR NOVAMENTE</Text>
        </Pressable>

        <Text style={styles.version}>Versão {appConfig.appVersion}</Text>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: colors.background },
  container: { flex: 1, paddingHorizontal: 24, paddingTop: 72 },
  brandMark: {
    width: 48, height: 48, borderRadius: 8, backgroundColor: colors.primary,
    alignItems: 'center', justifyContent: 'center', marginBottom: 28,
  },
  brandMarkText: { color: '#FFFFFF', fontSize: 24, fontWeight: '800' },
  eyebrow: { color: colors.primary, fontSize: 12, fontWeight: '800', marginBottom: 10 },
  title: { color: colors.text, fontSize: 36, lineHeight: 42, fontWeight: '800', maxWidth: 420, letterSpacing: 0 },
  subtitle: { color: colors.muted, fontSize: 16, lineHeight: 24, marginTop: 14, maxWidth: 460 },
  statusCard: {
    marginTop: 36, minHeight: 82, borderWidth: 1, borderColor: colors.border,
    borderRadius: 8, backgroundColor: colors.surface, paddingHorizontal: 16, paddingVertical: 14,
    alignItems: 'center', justifyContent: 'space-between', flexDirection: 'row',
  },
  statusLabel: { color: colors.text, fontSize: 14, fontWeight: '700', marginBottom: 4 },
  statusUrl: { color: colors.muted, fontSize: 12, maxWidth: 220 },
  statusBadge: { borderRadius: 6, paddingHorizontal: 9, paddingVertical: 7 },
  statusSuccess: { backgroundColor: '#DDF3E8' },
  statusDanger: { backgroundColor: '#F7DFDF' },
  statusBadgeText: { color: colors.text, fontSize: 11, fontWeight: '800' },
  primaryButton: {
    height: 52, borderRadius: 8, backgroundColor: colors.primary,
    alignItems: 'center', justifyContent: 'center', marginTop: 16,
  },
  primaryButtonPressed: { backgroundColor: colors.primaryPressed },
  buttonDisabled: { opacity: 0.45 },
  primaryButtonText: { color: '#FFFFFF', fontSize: 14, fontWeight: '800' },
  version: { color: colors.muted, fontSize: 12, textAlign: 'center', marginTop: 18 },
});
