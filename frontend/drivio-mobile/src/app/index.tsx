import { useQuery } from "@tanstack/react-query";
import { Ionicons } from "@expo/vector-icons";
import {
  Pressable,
  StyleSheet,
  Text,
  useWindowDimensions,
  View,
} from "react-native";
import { router } from "expo-router";
import { SafeAreaView } from "react-native-safe-area-context";
import { fetchHealth } from "../services/api";
import { colors, radius, spacing } from "../theme";

const quickActions = [
  { label: "Agora", icon: "car-sport-outline" as const },
  { label: "Agendar", icon: "calendar-outline" as const },
  { label: "Histórico", icon: "time-outline" as const },
];

export default function PassengerHomeScreen() {
  const { width } = useWindowDimensions();
  const isWide = width >= 760;
  const health = useQuery({
    queryKey: ["health"],
    queryFn: fetchHealth,
  });

  const isBackendUp = health.isSuccess && health.data.status === "UP";

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={[styles.shell, isWide && styles.shellWide]}>
        <View style={styles.header}>
          <View style={styles.brandRow}>
            <View style={styles.brandMark}>
              <Ionicons name="car-sport" size={22} color="#FFFFFF" />
            </View>
            <Text style={styles.brandName}>DRIVIO</Text>
          </View>
          <View style={styles.headerActions}>
            <View
              style={[
                styles.healthBadge,
                isBackendUp ? styles.healthUp : styles.healthDown,
              ]}
            >
              <View
                style={[
                  styles.healthDot,
                  isBackendUp ? styles.healthDotUp : styles.healthDotDown,
                ]}
              />
              <Text style={styles.healthText}>
                {isBackendUp ? "Online" : "Offline"}
              </Text>
            </View>
            <Pressable
              accessibilityRole="button"
              accessibilityLabel="Notificações"
              style={styles.iconButton}
            >
              <Ionicons
                name="notifications-outline"
                size={21}
                color={colors.ink}
              />
            </Pressable>
            <Pressable
              accessibilityRole="button"
              accessibilityLabel="Perfil"
              onPress={() => router.push("/login")}
              style={styles.avatarButton}
            >
              <Ionicons name="person" size={16} color="#FFFFFF" />
            </Pressable>
          </View>
        </View>

        <View style={[styles.content, isWide && styles.contentWide]}>
          <View style={styles.primaryColumn}>
            <Text style={styles.greeting}>Boa tarde</Text>
            <Text style={styles.title}>Para onde vamos?</Text>

            <View style={styles.routePanel}>
              <View style={styles.routeInputRow}>
                <View style={styles.originMarker}>
                  <View style={styles.originDot} />
                </View>
                <View style={styles.routeInputCopy}>
                  <Text style={styles.routeLabel}>Você está em</Text>
                  <Text style={styles.routeValue}>Localização atual</Text>
                </View>
              </View>
              <View style={styles.routeDivider} />
              <Pressable
                accessibilityRole="button"
                style={styles.routeInputRow}
              >
                <View style={styles.destinationMarker}>
                  <Ionicons name="location" size={17} color={colors.primary} />
                </View>
                <View style={styles.routeInputCopy}>
                  <Text style={styles.routeLabel}>Destino</Text>
                  <Text style={styles.destinationPlaceholder}>
                    Para onde você quer ir?
                  </Text>
                </View>
                <Ionicons name="search" size={20} color={colors.muted} />
              </Pressable>
            </View>

            <View style={styles.quickHeader}>
              <Text style={styles.sectionTitle}>Escolha sua corrida</Text>
            </View>
            <View style={styles.quickGrid}>
              {quickActions.map((action) => (
                <Pressable
                  key={action.label}
                  accessibilityRole="button"
                  style={styles.quickAction}
                >
                  <View style={styles.quickIcon}>
                    <Ionicons
                      name={action.icon}
                      size={22}
                      color={colors.primary}
                    />
                  </View>
                  <Text style={styles.quickLabel}>{action.label}</Text>
                  <Ionicons
                    name="chevron-forward"
                    size={18}
                    color={colors.muted}
                  />
                </Pressable>
              ))}
            </View>
          </View>

          {isWide && (
            <View style={styles.mapPreview}>
              <View style={styles.mapGrid}>
                <View style={[styles.street, styles.streetA]} />
                <View style={[styles.street, styles.streetB]} />
                <View style={[styles.street, styles.streetC]} />
                <View style={[styles.street, styles.streetD]} />
                <View style={styles.carPin}>
                  <Ionicons name="car-sport" size={24} color="#FFFFFF" />
                </View>
              </View>
              <View style={styles.mapStatus}>
                <Ionicons name="navigate" size={16} color={colors.primary} />
                <Text style={styles.mapStatusText}>
                  Motores disponíveis por perto
                </Text>
              </View>
            </View>
          )}
        </View>

        <View style={styles.bottomNav}>
          <Pressable accessibilityRole="button" style={styles.navItemActive}>
            <Ionicons name="home" size={21} color={colors.primary} />
            <Text style={styles.navLabelActive}>Início</Text>
          </Pressable>
          <Pressable accessibilityRole="button" style={styles.navItem}>
            <Ionicons name="car-sport-outline" size={21} color={colors.muted} />
            <Text style={styles.navLabel}>Corridas</Text>
          </Pressable>
          <Pressable accessibilityRole="button" style={styles.navItem}>
            <Ionicons
              name="chatbubble-outline"
              size={21}
              color={colors.muted}
            />
            <Text style={styles.navLabel}>Ajuda</Text>
          </Pressable>
          <Pressable
            accessibilityRole="button"
            onPress={() => router.push("/login")}
            style={styles.navItem}
          >
            <Ionicons name="person-outline" size={21} color={colors.muted} />
            <Text style={styles.navLabel}>Conta</Text>
          </Pressable>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: colors.background },
  shell: {
    flex: 1,
    width: "100%",
    maxWidth: 520,
    alignSelf: "center",
    backgroundColor: colors.background,
  },
  shellWide: { maxWidth: 1180 },
  header: {
    height: 72,
    paddingHorizontal: spacing.lg,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    backgroundColor: colors.surface,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  brandRow: { flexDirection: "row", alignItems: "center", gap: 9 },
  brandMark: {
    width: 38,
    height: 38,
    borderRadius: 8,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
  },
  brandName: {
    color: colors.ink,
    fontSize: 16,
    fontWeight: "900",
    letterSpacing: 1,
  },
  headerActions: { flexDirection: "row", alignItems: "center", gap: 8 },
  healthBadge: {
    height: 32,
    borderRadius: 16,
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 9,
  },
  healthUp: { backgroundColor: colors.primarySoft },
  healthDown: { backgroundColor: "#3A2028" },
  healthDot: { width: 7, height: 7, borderRadius: 4 },
  healthDotUp: { backgroundColor: colors.success },
  healthDotDown: { backgroundColor: colors.danger },
  healthText: { color: colors.ink, fontSize: 11, fontWeight: "700" },
  iconButton: {
    width: 38,
    height: 38,
    borderRadius: 19,
    alignItems: "center",
    justifyContent: "center",
    backgroundColor: colors.surfaceRaised,
  },
  avatarButton: {
    width: 38,
    height: 38,
    borderRadius: 19,
    alignItems: "center",
    justifyContent: "center",
    backgroundColor: colors.primary,
  },
  content: { flex: 1, paddingHorizontal: spacing.lg, paddingTop: 28 },
  contentWide: { flexDirection: "row", gap: 24, paddingHorizontal: 32 },
  primaryColumn: { flex: 1, maxWidth: 520 },
  greeting: {
    color: colors.muted,
    fontSize: 14,
    fontWeight: "600",
    marginBottom: 4,
  },
  title: {
    color: colors.ink,
    fontSize: 32,
    lineHeight: 38,
    fontWeight: "800",
    letterSpacing: 0,
    marginBottom: 18,
  },
  routePanel: {
    borderRadius: radius.md,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    overflow: "hidden",
  },
  routeInputRow: {
    minHeight: 72,
    flexDirection: "row",
    alignItems: "center",
    paddingHorizontal: 14,
  },
  originMarker: { width: 30, alignItems: "center", justifyContent: "center" },
  originDot: {
    width: 12,
    height: 12,
    borderRadius: 6,
    backgroundColor: colors.primary,
    borderWidth: 3,
    borderColor: colors.primarySoft,
  },
  destinationMarker: {
    width: 30,
    alignItems: "center",
    justifyContent: "center",
  },
  routeInputCopy: { flex: 1 },
  routeLabel: {
    color: colors.muted,
    fontSize: 11,
    fontWeight: "700",
    marginBottom: 3,
  },
  routeValue: { color: colors.ink, fontSize: 15, fontWeight: "700" },
  destinationPlaceholder: {
    color: colors.ink,
    fontSize: 16,
    fontWeight: "700",
  },
  routeDivider: {
    height: 1,
    backgroundColor: colors.border,
    marginLeft: 58,
    marginRight: 14,
  },
  quickHeader: { marginTop: 24, marginBottom: 10 },
  sectionTitle: { color: colors.ink, fontSize: 17, fontWeight: "800" },
  quickGrid: { gap: 8 },
  quickAction: {
    minHeight: 64,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radius.md,
    backgroundColor: colors.surface,
    flexDirection: "row",
    alignItems: "center",
    paddingHorizontal: 12,
  },
  quickIcon: {
    width: 42,
    height: 42,
    borderRadius: 8,
    backgroundColor: colors.primarySoft,
    alignItems: "center",
    justifyContent: "center",
    marginRight: 12,
  },
  quickLabel: { flex: 1, color: colors.ink, fontSize: 15, fontWeight: "700" },
  mapPreview: {
    flex: 1.15,
    minHeight: 420,
    maxHeight: 520,
    borderRadius: radius.md,
    overflow: "hidden",
    backgroundColor: "#121A29",
    marginTop: 4,
    position: "relative",
  },
  mapGrid: { flex: 1, position: "relative", overflow: "hidden" },
  street: { position: "absolute", backgroundColor: "#263449", borderRadius: 2 },
  streetA: {
    width: 24,
    height: "140%",
    left: "18%",
    top: "-20%",
    transform: [{ rotate: "18deg" }],
  },
  streetB: {
    width: 18,
    height: "140%",
    right: "24%",
    top: "-20%",
    transform: [{ rotate: "-12deg" }],
  },
  streetC: {
    height: 20,
    width: "140%",
    left: "-20%",
    top: "28%",
    transform: [{ rotate: "-8deg" }],
  },
  streetD: {
    height: 16,
    width: "140%",
    left: "-20%",
    bottom: "24%",
    transform: [{ rotate: "12deg" }],
  },
  carPin: {
    position: "absolute",
    width: 48,
    height: 48,
    borderRadius: 24,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
    left: "46%",
    top: "44%",
    borderWidth: 5,
    borderColor: "#121A29",
  },
  mapStatus: {
    position: "absolute",
    left: 16,
    right: 16,
    bottom: 16,
    height: 48,
    borderRadius: 8,
    backgroundColor: colors.surfaceRaised,
    flexDirection: "row",
    alignItems: "center",
    paddingHorizontal: 14,
    gap: 8,
  },
  mapStatusText: { color: colors.ink, fontSize: 13, fontWeight: "700" },
  bottomNav: {
    height: 68,
    borderTopWidth: 1,
    borderTopColor: colors.border,
    backgroundColor: colors.surface,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-around",
  },
  navItem: {
    minWidth: 72,
    height: 56,
    alignItems: "center",
    justifyContent: "center",
    gap: 3,
  },
  navItemActive: {
    minWidth: 72,
    height: 56,
    alignItems: "center",
    justifyContent: "center",
    gap: 3,
    borderTopWidth: 2,
    borderTopColor: colors.primary,
  },
  navLabel: { color: colors.muted, fontSize: 10, fontWeight: "600" },
  navLabelActive: { color: colors.primary, fontSize: 10, fontWeight: "800" },
});
