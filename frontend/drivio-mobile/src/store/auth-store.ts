import * as SecureStore from "expo-secure-store";
import { Platform } from "react-native";
import { create } from "zustand";

const ACCESS_TOKEN_KEY = "drivio.access-token";
const EXPIRES_AT_KEY = "drivio.expires-at";

interface AuthState {
  accessToken: string | null;
  expiresAt: number | null;
  isHydrated: boolean;
  isAuthenticated: boolean;
  hydrate: () => Promise<void>;
  setSession: (accessToken: string, expiresIn?: number) => Promise<void>;
  clearSession: () => Promise<void>;
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  expiresAt: null,
  isHydrated: false,
  isAuthenticated: false,

  hydrate: async () => {
    if (Platform.OS === "web") {
      set({ isHydrated: true });
      return;
    }

    const accessToken = await SecureStore.getItemAsync(ACCESS_TOKEN_KEY);
    const expiresAtValue = await SecureStore.getItemAsync(EXPIRES_AT_KEY);
    const expiresAt = expiresAtValue ? Number(expiresAtValue) : null;

    if (!accessToken || (expiresAt !== null && Date.now() >= expiresAt)) {
      await SecureStore.deleteItemAsync(ACCESS_TOKEN_KEY);
      await SecureStore.deleteItemAsync(EXPIRES_AT_KEY);
      set({
        accessToken: null,
        expiresAt: null,
        isHydrated: true,
        isAuthenticated: false,
      });
      return;
    }

    set({ accessToken, expiresAt, isHydrated: true, isAuthenticated: true });
  },

  setSession: async (accessToken, expiresIn) => {
    const expiresAt = expiresIn ? Date.now() + expiresIn * 1000 : null;

    if (Platform.OS !== "web") {
      await SecureStore.setItemAsync(ACCESS_TOKEN_KEY, accessToken);
      if (expiresAt !== null) {
        await SecureStore.setItemAsync(EXPIRES_AT_KEY, String(expiresAt));
      }
    }

    set({ accessToken, expiresAt, isHydrated: true, isAuthenticated: true });
  },

  clearSession: async () => {
    if (Platform.OS !== "web") {
      await SecureStore.deleteItemAsync(ACCESS_TOKEN_KEY);
      await SecureStore.deleteItemAsync(EXPIRES_AT_KEY);
    }
    set({
      accessToken: null,
      expiresAt: null,
      isHydrated: true,
      isAuthenticated: false,
    });
  },
}));
