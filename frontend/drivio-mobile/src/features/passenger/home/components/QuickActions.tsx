import { Ionicons } from '@expo/vector-icons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, radius } from '../../../../theme';

const quickActions = [
  { label: 'Agora', caption: 'Saia já', icon: 'car-sport-outline' as const },
  { label: 'Agendar', caption: 'Planeje', icon: 'calendar-outline' as const },
  { label: 'Histórico', caption: 'Suas viagens', icon: 'time-outline' as const },
];

export function QuickActions() {
  return (
    <View>
      <Text style={styles.title}>Como você quer viajar?</Text>
      <View style={styles.grid}>
        {quickActions.map((action) => (
          <Pressable accessibilityRole="button" key={action.label} style={({ pressed }) => [styles.card, pressed && styles.pressed]}>
            <View style={styles.iconBox}>
              <Ionicons name={action.icon} size={21} color={colors.primary} />
            </View>
            <Text style={styles.label}>{action.label}</Text>
            <Text style={styles.caption}>{action.caption}</Text>
          </Pressable>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  title: { color: colors.ink, fontSize: 17, fontWeight: '800', marginBottom: 12 },
  grid: { flexDirection: 'row', gap: 8 },
  card: {
    flex: 1,
    minWidth: 100,
    minHeight: 112,
    borderRadius: radius.lg,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    padding: 12,
  },
  pressed: { borderColor: colors.primary, backgroundColor: colors.surfaceRaised },
  iconBox: { width: 38, height: 38, borderRadius: 10, backgroundColor: colors.primarySoft, alignItems: 'center', justifyContent: 'center', marginBottom: 10 },
  label: { color: colors.ink, fontSize: 13, fontWeight: '800' },
  caption: { color: colors.muted, fontSize: 10, marginTop: 3, fontWeight: '600' },
});
