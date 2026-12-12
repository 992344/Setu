import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import React, { useEffect, useState } from 'react';
import { FlatList, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { api, Group } from '../../api';
import { Header } from '../../components/Header';
import { Chip, Dot, Empty, ErrorText, Loading } from '../../components/ui';
import { colors, dotLabel, radius } from '../../theme';

const COLUMNS: { key: string; label: string; filter?: string }[] = [
  { key: 'surname', label: 'आडनाव', filter: 'surname' },
  { key: 'section', label: 'विभाग / गल्ली', filter: 'section' },
  { key: 'houseNo', label: 'घर क्रमांक', filter: 'houseNo' },
  { key: 'color', label: 'रंग', filter: 'color' },
  { key: 'ageGroup', label: 'वयोगट' },
  { key: 'gender', label: 'लिंग', filter: 'gender' },
  { key: 'workStatus', label: 'कामाची स्थिती', filter: 'workStatus' },
];

const AGE: Record<string, [string, string?]> = { '18-25': ['18', '25'], '26-35': ['26', '35'], '36-45': ['36', '45'], '46-60': ['46', '60'], '60+': ['61'] };

export default function Lists() {
  const [col, setCol] = useState(COLUMNS[0]);
  const [groups, setGroups] = useState<Group[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setLoading(true);
    setError(null);
    api
      .groups(col.key)
      .then(setGroups)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, [col]);

  const open = (g: Group) => {
    const params: Record<string, string> = {};
    if (col.key === 'ageGroup') {
      const [min, max] = AGE[g.value] ?? [];
      if (min) params.minAge = min;
      if (max) params.maxAge = max;
    } else if (col.filter) {
      params[col.filter] = g.value === '(none)' ? (col.key === 'color' ? 'NONE' : '') : g.value;
    }
    router.push({ pathname: '/search', params });
  };

  const label = (g: Group) => {
    if (g.value === '(none)') return col.key === 'color' ? 'अजून ठरवलं नाही' : '(माहिती नाही)';
    if (col.key === 'color') return dotLabel[g.value] ?? g.value;
    if (col.key === 'gender') return g.value === 'Male' ? 'पुरुष' : g.value === 'Female' ? 'स्त्री' : g.value;
    if (col.key === 'workStatus') return g.value === 'PENDING' ? 'काम बाकी' : 'काम पूर्ण';
    if (col.key === 'houseNo') return `घर ${g.value}`;
    return g.value;
  };

  return (
    <View style={{ flex: 1 }}>
      <Header title="याद्या" subtitle="गटानुसार मतदारांची संख्या" />
      <View>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ padding: 16, paddingBottom: 8 }}>
          {COLUMNS.map((c) => (
            <Chip key={c.key} label={c.label} active={c.key === col.key} onPress={() => setCol(c)} />
          ))}
        </ScrollView>
      </View>
      <ErrorText text={error} />
      <FlatList
        data={groups}
        keyExtractor={(g) => g.value}
        contentContainerStyle={{ paddingHorizontal: 16, paddingBottom: 24 }}
        ListEmptyComponent={loading ? <Loading /> : <Empty text="माहिती नाही" icon="list" />}
        renderItem={({ item }) => (
          <Pressable onPress={() => open(item)} style={({ pressed }) => [st.row, pressed && { opacity: 0.8 }]}>
            {col.key === 'color' && <View style={{ marginRight: 10 }}><Dot color={item.value} /></View>}
            <View style={{ flex: 1 }}>
              <Text style={st.name} numberOfLines={1}>{label(item)}</Text>
              <View style={st.barBg}>
                <View style={[st.bar, { width: `${Math.max(2, item.percent)}%` }]} />
              </View>
            </View>
            <View style={{ alignItems: 'flex-end', marginLeft: 12 }}>
              <Text style={st.count}>{item.count}</Text>
              <Text style={st.pct}>{item.percent}%</Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={colors.muted} style={{ marginLeft: 6 }} />
          </Pressable>
        )}
      />
    </View>
  );
}

const st = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', backgroundColor: '#fff', borderRadius: radius.md, padding: 12, marginBottom: 8, borderWidth: 1, borderColor: colors.border },
  name: { fontSize: 15.5, fontWeight: '700', color: colors.text },
  barBg: { height: 6, backgroundColor: colors.bg, borderRadius: 3, marginTop: 6, overflow: 'hidden' },
  bar: { height: 6, backgroundColor: colors.teal, borderRadius: 3 },
  count: { fontSize: 18, fontWeight: '800', color: colors.navy },
  pct: { fontSize: 11, color: colors.muted },
});
