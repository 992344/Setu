import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import React from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';

/** Flat navy header with a gold underline, used on every screen. */
export function Header({ title, subtitle, back, right }: { title: string; subtitle?: string; back?: boolean; right?: React.ReactNode }) {
  const insets = useSafeAreaInsets();
  return (
    <View style={[st.wrap, { paddingTop: insets.top + 10 }]}>
      <View style={st.row}>
        {back && (
          <Pressable onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))} hitSlop={12} style={{ marginRight: 10 }}>
            <Ionicons name="arrow-back" size={24} color="#fff" />
          </Pressable>
        )}
        <View style={{ flex: 1 }}>
          <Text style={st.title} numberOfLines={1}>
            {title}
          </Text>
          {subtitle ? (
            <Text style={st.subtitle} numberOfLines={1}>
              {subtitle}
            </Text>
          ) : null}
        </View>
        {right}
      </View>
    </View>
  );
}

const st = StyleSheet.create({
  wrap: { backgroundColor: colors.navy, paddingHorizontal: 16, paddingBottom: 14, borderBottomWidth: 3, borderBottomColor: colors.gold },
  row: { flexDirection: 'row', alignItems: 'center' },
  title: { color: '#fff', fontSize: 20, fontWeight: '800' },
  subtitle: { color: '#C9D6E3', fontSize: 12.5, marginTop: 2 },
});
