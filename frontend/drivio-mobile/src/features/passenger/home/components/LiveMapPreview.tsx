import { Ionicons } from '@expo/vector-icons';
import { StyleSheet, Text, View } from 'react-native';
import { colors, radius } from '../../../../theme';

export function LiveMapPreview() {
  return (
    <View style={styles.map}>
      <View style={styles.grid}>
        <View style={[styles.street, styles.streetA]} />
        <View style={[styles.street, styles.streetB]} />
        <View style={[styles.street, styles.streetC]} />
        <View style={[styles.street, styles.streetD]} />
        <View style={styles.routeLine} />
        <View style={styles.originPin}><View style={styles.originCore} /></View>
        <View style={styles.carPin}><Ionicons name="car-sport" size={20} color="#FFFFFF" /></View>
      </View>
      <View style={styles.statusCard}>
        <View style={styles.statusIcon}><Ionicons name="navigate" size={16} color={colors.primary} /></View>
        <View>
          <Text style={styles.statusLabel}>Motoristas próximos</Text>
          <Text style={styles.statusValue}>Disponibilidade em tempo real</Text>
        </View>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  map: { flex: 1, minHeight: 420, maxHeight: 540, borderRadius: radius.lg, overflow: 'hidden', backgroundColor: '#0C1525', borderWidth: 1, borderColor: colors.border },
  grid: { flex: 1, position: 'relative', overflow: 'hidden' },
  street: { position: 'absolute', backgroundColor: '#1C2A40', borderRadius: 3 },
  streetA: { width: 20, height: '140%', left: '20%', top: '-20%', transform: [{ rotate: '18deg' }] },
  streetB: { width: 16, height: '140%', right: '24%', top: '-20%', transform: [{ rotate: '-12deg' }] },
  streetC: { height: 18, width: '140%', left: '-20%', top: '34%', transform: [{ rotate: '-8deg' }] },
  streetD: { height: 14, width: '140%', left: '-20%', bottom: '22%', transform: [{ rotate: '11deg' }] },
  routeLine: { position: 'absolute', width: 150, height: 3, borderRadius: 2, backgroundColor: colors.primary, left: '34%', top: '48%', transform: [{ rotate: '-22deg' }] },
  originPin: { position: 'absolute', width: 22, height: 22, borderRadius: 11, backgroundColor: 'rgba(79,124,246,0.24)', alignItems: 'center', justifyContent: 'center', left: '28%', top: '54%' },
  originCore: { width: 8, height: 8, borderRadius: 4, backgroundColor: '#FFFFFF' },
  carPin: { position: 'absolute', width: 44, height: 44, borderRadius: 22, backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center', left: '62%', top: '34%', borderWidth: 4, borderColor: '#0C1525', shadowColor: '#4F7CF6', shadowOpacity: 0.35, shadowRadius: 14 },
  statusCard: { position: 'absolute', left: 16, right: 16, bottom: 16, minHeight: 58, borderRadius: 12, backgroundColor: 'rgba(16,26,43,0.96)', borderWidth: 1, borderColor: colors.border, flexDirection: 'row', alignItems: 'center', paddingHorizontal: 12, gap: 10 },
  statusIcon: { width: 34, height: 34, borderRadius: 17, backgroundColor: colors.primarySoft, alignItems: 'center', justifyContent: 'center' },
  statusLabel: { color: colors.ink, fontSize: 12, fontWeight: '800' },
  statusValue: { color: colors.muted, fontSize: 10, marginTop: 2 },
});
