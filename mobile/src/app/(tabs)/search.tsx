import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect, useLocalSearchParams } from 'expo-router';
import React, { useCallback, useEffect, useRef, useState } from 'react';
import { FlatList, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { api, Voter } from '../../api';
import { Header } from '../../components/Header';
import { Chip, Empty, ErrorText, Loading } from '../../components/ui';
import { VoterCard } from '../../components/VoterCard';
import { colors, radius } from '../../theme';

const FILTER_LABELS: Record<string, (v: string) => string> = {
  color: (v) => ({ GREEN: 'आपला', YELLOW: 'तटस्थ', RED: 'विरोधी', NONE: 'रंग नाही' })[v] ?? v,
  voted: (v) => (v === 'true' ? 'मतदान झाले' : 'मतदान बाकी'),
  hasMobile: (v) => (v === 'true' ? 'मोबाईल आहे' : 'मोबाईल नाही'),
  workStatus: (v) => (v === 'PENDING' ? 'काम बाकी' : 'काम पूर्ण'),
  important: () => 'महत्त्वाचे',
  needsReview: () => 'तपासायचे',
  surname: (v) => `आडनाव: ${v}`,
  houseNo: (v) => `घर: ${v}`,
  section: (v) => `विभाग: ${v}`,
  gender: (v) => (v === 'Male' ? 'पुरुष' : 'स्त्री'),
  minAge: (v) => `वय ${v}+`,
  maxAge: (v) => `वय ≤ ${v}`,
  familyId: () => 'एक कुटुंब',
};

export default function Search() {
  const params = useLocalSearchParams<Record<string, string>>();
  const [q, setQ] = useState('');
  const [filters, setFilters] = useState<Record<string, string>>({});
  const [items, setItems] = useState<Voter[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [last, setLast] = useState(true);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // filters arriving from Home / Lists
  useEffect(() => {
    const f: Record<string, string> = {};
    for (const k of Object.keys(FILTER_LABELS)) if (params[k]) f[k] = String(params[k]);
    setFilters(f);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [JSON.stringify(params)]);

  const load = useCallback(
    async (p: number) => {
      setLoading(true);
      setError(null);
      try {
        const res = await api.voters({ ...filters, q: q.trim() || undefined }, p, 40);
        setItems((prev) => (p === 0 ? res.content : [...prev, ...res.content]));
        setTotal(res.totalElements);
        setPage(p);
        setLast(res.last);
      } catch (e: any) {
        setError(e.message);
      } finally {
        setLoading(false);
      }
    },
    [filters, q],
  );

  useEffect(() => {
    if (timer.current) clearTimeout(timer.current);
    timer.current = setTimeout(() => load(0), 300);
    return () => {
      if (timer.current) clearTimeout(timer.current);
    };
  }, [load]);

  useFocusEffect(
    useCallback(() => {
      if (items.length) load(0);
      // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []),
  );

  const toggle = (k: string, v: string) =>
    setFilters((f) => {
      const n = { ...f };
      if (n[k] === v) delete n[k];
      else n[k] = v;
      return n;
    });

  return (
    <View style={{ flex: 1 }}>
      <Header title="मतदार शोधा" subtitle={`${total} मतदार सापडले`} />
      <View style={st.searchWrap}>
        <Ionicons name="search" size={18} color={colors.muted} />
        <TextInput
          value={q}
          onChangeText={setQ}
          placeholder="नाव, वडिलांचे नाव, EPIC, घर नं., मोबाईल"
          placeholderTextColor={colors.muted}
          style={st.search}
          autoCorrect={false}
        />
        {q ? (
          <Pressable onPress={() => setQ('')}>
            <Ionicons name="close" size={18} color={colors.muted} />
          </Pressable>
        ) : null}
      </View>
      <Text style={st.hint}>नावं इंग्रजीत आहेत (उदा. "Gayakwad"). मराठीत शोधायचं असेल तर AI सहाय्यक वापरा.</Text>
      <View>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: 16, paddingBottom: 8 }}>
          {Object.entries(filters)
            .filter(([k]) => !['color', 'voted', 'workStatus'].includes(k))
            .map(([k, v]) => (
              <Chip key={k} label={`${FILTER_LABELS[k]?.(v) ?? k} ✕`} active onPress={() => toggle(k, v)} />
            ))}
          <Chip label="आपला" color="GREEN" active={filters.color === 'GREEN'} onPress={() => toggle('color', 'GREEN')} />
          <Chip label="तटस्थ" color="YELLOW" active={filters.color === 'YELLOW'} onPress={() => toggle('color', 'YELLOW')} />
          <Chip label="विरोधी" color="RED" active={filters.color === 'RED'} onPress={() => toggle('color', 'RED')} />
          <Chip label="रंग नाही" active={filters.color === 'NONE'} onPress={() => toggle('color', 'NONE')} />
          <Chip label="मतदान बाकी" active={filters.voted === 'false'} onPress={() => toggle('voted', 'false')} />
          <Chip label="काम बाकी" active={filters.workStatus === 'PENDING'} onPress={() => toggle('workStatus', 'PENDING')} />
        </ScrollView>
      </View>
      <ErrorText text={error} />
      <FlatList
        data={items}
        keyExtractor={(v) => String(v.id)}
        renderItem={({ item }) => <VoterCard v={item} />}
        contentContainerStyle={{ paddingHorizontal: 16, paddingBottom: 24 }}
        onEndReached={() => !loading && !last && load(page + 1)}
        onEndReachedThreshold={0.4}
        ListEmptyComponent={loading ? <Loading /> : <Empty text="कोणी सापडलं नाही" />}
        ListFooterComponent={loading && items.length ? <Loading /> : undefined}
        keyboardShouldPersistTaps="handled"
      />
    </View>
  );
}

const st = StyleSheet.create({
  searchWrap: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: '#fff',
    margin: 16,
    marginBottom: 4,
    paddingHorizontal: 12,
    borderRadius: radius.md,
    borderWidth: 1,
    borderColor: colors.border,
  },
  search: { flex: 1, paddingVertical: 12, paddingHorizontal: 8, fontSize: 16, color: colors.text },
  hint: { color: colors.muted, fontSize: 11.5, marginHorizontal: 16, marginBottom: 8 },
});
