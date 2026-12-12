import Ionicons from '@expo/vector-icons/Ionicons';
import { Redirect } from 'expo-router';
import { Tabs } from 'expo-router/js-tabs';
import React from 'react';
import { View } from 'react-native';
import { useAuth } from '../../auth';
import { colors } from '../../theme';

export default function TabsLayout() {
  const { user } = useAuth();
  if (!user) return <Redirect href="/login" />;
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.navy,
        tabBarInactiveTintColor: colors.muted,
        tabBarStyle: { height: 64, paddingBottom: 8, paddingTop: 6, borderTopColor: colors.border },
        tabBarLabelStyle: { fontSize: 11.5, fontWeight: '700' },
      }}
    >
      <Tabs.Screen name="index" options={{ title: 'होम', tabBarIcon: ({ color }) => <Ionicons name="home" size={22} color={color as string} /> }} />
      <Tabs.Screen name="search" options={{ title: 'शोध', tabBarIcon: ({ color }) => <Ionicons name="search" size={22} color={color as string} /> }} />
      <Tabs.Screen
        name="assistant"
        options={{
          title: 'AI सहाय्यक',
          tabBarIcon: ({ focused }) => (
            <View
              style={{
                width: 52,
                height: 52,
                borderRadius: 26,
                marginTop: -22,
                backgroundColor: focused ? colors.gold : colors.navy,
                alignItems: 'center',
                justifyContent: 'center',
                borderWidth: 3,
                borderColor: '#fff',
              }}
            >
              <Ionicons name="sparkles" size={24} color="#fff" />
            </View>
          ),
        }}
      />
      <Tabs.Screen name="lists" options={{ title: 'याद्या', tabBarIcon: ({ color }) => <Ionicons name="list" size={22} color={color as string} /> }} />
      <Tabs.Screen
        name="more"
        options={{ title: 'अधिक', tabBarIcon: ({ color }) => <Ionicons name="ellipsis-horizontal-circle" size={22} color={color as string} /> }}
      />
    </Tabs>
  );
}
