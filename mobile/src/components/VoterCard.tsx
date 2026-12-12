import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import React from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import type { Voter } from '../api';
import { colors, genderLabel, printedRelation, radius, relationLabel } from '../theme';
import { Dot } from './ui';

export function VoterCard({ v, showRelation }: { v: Voter; showRelation?: boolean }) {
  const rel = showRelation && v.relationToSelected ? relationLabel[v.relationToSelected] ?? v.relationToSelected : null;
  return (
    <Pressable
      onPress={() => router.push({ pathname: '/voter/[id]', params: { id: String(v.id) } })}
      style={({ pressed }) => [st.card, pressed && { opacity: 0.8 }]}
    >
      <View style={[st.avatar, { borderColor: v.color ? undefined : colors.border }]}>
        <Text style={st.serial}>{v.serialNo ?? '-'}</Text>
        <Text style={st.serialLabel}>अ.क्र.</Text>
      </View>
      <View style={{ flex: 1 }}>
        {rel && <Text style={st.rel}>{rel}</Text>}
        <Text style={st.name} numberOfLines={1}>
          {v.name ?? '(नाव नाही)'}
        </Text>
        <Text style={st.meta} numberOfLines={1}>
          {v.age ?? '-'} वर्षे · {genderLabel(v.gender)}
          {v.houseNo ? ` · घर ${v.houseNo}` : ''}
          {v.relativeName ? ` · ${printedRelation[v.relationType ?? ''] ?? ''}: ${v.relativeName}` : ''}
        </Text>
        <View style={st.badges}>
          {v.voted && <Badge text="मतदान झाले" color={colors.teal} />}
          {v.important && <Badge text="★ महत्त्वाचे" color={colors.gold} />}
          {v.workStatus === 'PENDING' && <Badge text="काम बाकी" color={colors.danger} />}
          {v.mobile && <Ionicons name="call" size={13} color={colors.teal} />}
        </View>
      </View>
      <Dot color={v.color} size={16} />
    </Pressable>
  );
}

function Badge({ text, color }: { text: string; color: string }) {
  return (
    <View style={[st.badge, { borderColor: color }]}>
      <Text style={{ color, fontSize: 11, fontWeight: '700' }}>{text}</Text>
    </View>
  );
}

const st = StyleSheet.create({
  card: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: 12,
    marginBottom: 8,
    borderWidth: 1,
    borderColor: colors.border,
    gap: 12,
  },
  avatar: {
    width: 48,
    height: 48,
    borderRadius: 10,
    backgroundColor: colors.tealLight,
    alignItems: 'center',
    justifyContent: 'center',
  },
  serial: { fontSize: 16, fontWeight: '800', color: colors.teal },
  serialLabel: { fontSize: 9, color: colors.teal },
  rel: { fontSize: 11, fontWeight: '800', color: colors.gold, marginBottom: 1 },
  name: { fontSize: 16, fontWeight: '700', color: colors.text },
  meta: { fontSize: 12.5, color: colors.muted, marginTop: 2 },
  badges: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: 4, flexWrap: 'wrap' },
  badge: { borderWidth: 1, borderRadius: 6, paddingHorizontal: 5, paddingVertical: 1 },
});
