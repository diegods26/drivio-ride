import { ReactNode } from "react";
import { Pressable, StyleSheet, ViewStyle } from "react-native";
import { colors } from "../theme";

interface IconButtonProps {
  accessibilityLabel: string;
  onPress: () => void;
  children: ReactNode;
  variant?: "surface" | "ink";
  size?: number;
  style?: ViewStyle;
}

export function IconButton({
  accessibilityLabel,
  onPress,
  children,
  variant = "surface",
  size = 42,
  style,
}: IconButtonProps) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={accessibilityLabel}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        {
          width: size,
          height: size,
          borderRadius: size / 2,
          backgroundColor: variant === "ink" ? colors.ink : colors.surface,
        },
        variant === "surface" && styles.surface,
        pressed && styles.pressed,
        style,
      ]}
    >
      {children}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: { alignItems: "center", justifyContent: "center" },
  surface: { borderWidth: 1, borderColor: colors.border },
  pressed: { opacity: 0.72 },
});
