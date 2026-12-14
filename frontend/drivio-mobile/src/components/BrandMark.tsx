import { Ionicons } from "@expo/vector-icons";
import { StyleSheet, View } from "react-native";
import { colors } from "../theme";

interface BrandMarkProps {
  size?: number;
}

export function BrandMark({ size = 56 }: BrandMarkProps) {
  return (
    <View
      style={[
        styles.mark,
        { width: size, height: size, borderRadius: size / 4 },
      ]}
    >
      <Ionicons name="car-sport" size={size * 0.54} color="#FFFFFF" />
    </View>
  );
}

const styles = StyleSheet.create({
  mark: {
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
  },
});
