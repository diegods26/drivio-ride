import { Ionicons } from '@expo/vector-icons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, radius } from '../../../../theme';

export function RideRouteCard() {
  return (
    <View style={styles.card}>
      <View style={styles.row}>
        <View style={styles.originRail}>
          <View style={styles.originDot} />
          <View style={styles.railLine} />
          <View style={styles.destinationDot}>
            <Ionicons name="location" size={12} color="#FFFFFF" />
          </View>
        </View>
        <View style={styles.rows}>
          <View style={styles.locationRow}>
            <View>
              <Text style={styles.label}>Saindo de</Text>
              <Text style={styles.value}>Minha localização</Text>
            </View>
            <Ionicons name="locate-outline" size={19} color={colors.muted} />
          </View>
          <View style={styles.separator} />
          <Pressable accessibilityRole="button" style={styles.locationRow}>
            <View>
              <Text style={styles.label}>Destino</Text>
              <Text style={styles.destination}>Para onde você quer ir?</Text>
            </View>
            <View style={styles.searchButton}>
              <Ionicons name="search" size={17} color="#FFFFFF" />
            </View>
          </Pressable>
        </View>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.surface,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.border,
    padding: 14,
  },
  row: { flexDirection: 'row', minHeight: 128 },
  originRail: { width: 34, alignItems: 'center', paddingVertical: 12 },
  originDot: { width: 11, height: 11, borderRadius: 6, backgroundColor: colors.primary },
  railLine: { width: 1, flex: 1, backgroundColor: colors.border, marginVertical: 8 },
  destinationDot: { width: 23, height: 23, borderRadius: 12, backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center' },
  rows: { flex: 1 },
  locationRow: { height: 58, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 4 },
  label: { color: colors.muted, fontSize: 11, fontWeight: '700', marginBottom: 4 },
  value: { color: colors.ink, fontSize: 15, fontWeight: '700' },
  destination: { color: colors.ink, fontSize: 16, fontWeight: '800' },
  separator: { height: 1, backgroundColor: colors.border },
  searchButton: { width: 36, height: 36, borderRadius: 18, backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center' },
});
