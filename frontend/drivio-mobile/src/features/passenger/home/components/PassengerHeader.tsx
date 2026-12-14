import { Ionicons } from '@expo/vector-icons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { IconButton } from '../../../../components/IconButton';
import { colors } from '../../../../theme';

interface PassengerHeaderProps {
  backendUp: boolean;
  onProfile: () => void;
}

export function PassengerHeader({ backendUp, onProfile }: PassengerHeaderProps) {
  return (
    <View style={styles.header}>
      <View style={styles.brandRow}>
        <View style={styles.brandMark}>
          <Ionicons name="car-sport" size={20} color="#FFFFFF" />
        </View>
        <View>
          <Text style={styles.brandName}>DRIVIO</Text>
          <Text style={styles.brandCaption}>Mobilidade segura</Text>
        </View>
      </View>

      <View style={styles.actions}>
        <View style={styles.statusPill}>
          <View style={[styles.statusDot, backendUp ? styles.online : styles.offline]} />
        </View>
        <IconButton accessibilityLabel="Notificações" onPress={() => undefined} size={40}>
          <Ionicons name="notifications-outline" size={19} color={colors.ink} />
        </IconButton>
        <IconButton accessibilityLabel="Perfil" onPress={onProfile} size={40} variant="ink">
          <Ionicons name="person" size={15} color="#FFFFFF" />
        </IconButton>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  header: {
    height: 76,
    paddingHorizontal: 24,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  brandRow: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  brandMark: {
    width: 40,
    height: 40,
    borderRadius: 12,
    backgroundColor: colors.primary,
    alignItems: 'center',
    justifyContent: 'center',
  },
  brandName: { color: colors.ink, fontSize: 15, fontWeight: '900', letterSpacing: 1.2 },
  brandCaption: { color: colors.muted, fontSize: 10, marginTop: 2, fontWeight: '600' },
  actions: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  statusPill: {
    height: 40,
    width: 34,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  statusDot: { width: 8, height: 8, borderRadius: 4 },
  online: { backgroundColor: colors.success },
  offline: { backgroundColor: colors.danger },
});
